package com.moneyview.fintech.data.repository

import com.moneyview.fintech.data.analytics.FintechAnalyticsTracker
import com.moneyview.fintech.data.backend.MoneyviewBackendServer
import com.moneyview.fintech.data.local.UpiTxnDao
import com.moneyview.fintech.data.local.UpiTxnEntity
import com.moneyview.fintech.data.local.UserProfileDao
import com.moneyview.fintech.data.local.UserProfileEntity
import com.moneyview.fintech.data.network.FintechHttpClientFactory
import com.moneyview.fintech.data.network.NetworkSimulationController
import com.moneyview.fintech.upisdk.UpiSdkClient
import com.moneyview.fintech.upisdk.UpiTransactionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpiRepositoryTest {

    private class FakeUpiTxnDao : UpiTxnDao {
        private val store = LinkedHashMap<String, UpiTxnEntity>()
        private val flow = MutableStateFlow<List<UpiTxnEntity>>(emptyList())

        override fun observeAll(): Flow<List<UpiTxnEntity>> = flow
        override suspend fun getById(txnId: String): UpiTxnEntity? = store[txnId]
        override suspend fun upsert(txn: UpiTxnEntity) {
            store[txn.transactionId] = txn
            flow.value = store.values.sortedByDescending { it.timestampEpochMs }
        }
    }

    private class FakeUserProfileDao : UserProfileDao {
        private val flow = MutableStateFlow<UserProfileEntity?>(
            UserProfileEntity(
                fullName = "Test User",
                phone = "9876543210",
                maskedPan = "ABXXXXX34F",
                creditScore = 774,
                monthlyIncomeInr = 85000L,
                existingEmisInr = 12000L,
                employmentType = "SALARIED",
                kycVerified = true,
                bankBalancePaise = 25_000_00L
            )
        )

        override fun observeProfile(): Flow<UserProfileEntity?> = flow
        override suspend fun getProfile(): UserProfileEntity? = flow.value
        override suspend fun upsert(profile: UserProfileEntity) {
            flow.value = profile
        }
        override suspend fun updateBankBalance(balancePaise: Long) {
            flow.value = flow.value?.copy(bankBalancePaise = balancePaise)
        }
    }

    private lateinit var server: MoneyviewBackendServer

    @Before
    fun setup() {
        server = MoneyviewBackendServer(UpiSdkClient()).apply { start() }
    }

    @After
    fun tearDown() {
        server.stop()
    }

    @Test
    fun realHttpOtpVerificationRejectsWrongCodeAndAcceptsGeneratedCode() {
        val client = FintechHttpClientFactory.create(NetworkSimulationController())
        val sendReq = Request.Builder()
            .url("${server.baseUrl}/v1/auth/otp/send")
            .post("""{"phone":"9876543210"}""".toRequestBody("application/json".toMediaType()))
            .build()

        val otpCode = client.newCall(sendReq).execute().use { resp ->
            assertEquals(200, resp.code)
            JSONObject(resp.body!!.string()).getString("otpCode")
        }

        // Wrong OTP must fail with 401
        val badVerify = Request.Builder()
            .url("${server.baseUrl}/v1/auth/otp/verify")
            .post("""{"phone":"9876543210","otp":"000000"}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(badVerify).execute().use { resp ->
            assertEquals(401, resp.code)
        }

        // Valid OTP succeeds with 200
        val goodVerify = Request.Builder()
            .url("${server.baseUrl}/v1/auth/otp/verify")
            .post("""{"phone":"9876543210","otp":"$otpCode"}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(goodVerify).execute().use { resp ->
            assertEquals(200, resp.code)
        }
    }

    @Test
    fun kotlinCoroutineBridgeHandlesDeemedSettlementAndDebitsBankBalance() = runTest {
        val txnDao = FakeUpiTxnDao()
        val profileDao = FakeUserProfileDao()
        val netController = NetworkSimulationController()
        val httpClient = FintechHttpClientFactory.create(netController)
        val repo = UpiRepository(
            UpiSdkClient(),
            txnDao,
            profileDao,
            server,
            httpClient,
            netController,
            FintechAnalyticsTracker()
        )

        val initResult = repo.payViaUpi(
            payeeVpa = "deemed.store@okaxis",
            payeeName = "Deemed Store",
            amountPaise = 250_00L,
            note = "Test",
            mpin = "4321"
        )
        assertTrue(initResult.isSuccess)
        val initialTxn = initResult.getOrThrow()
        assertEquals(UpiTransactionState.DEEMED.name, initialTxn.state)
        assertEquals(24_750_00L, profileDao.getProfile()!!.bankBalancePaise)

        val poll1 = repo.refreshTransactionStatus(initialTxn.transactionId).getOrThrow()
        assertEquals(UpiTransactionState.DEEMED.name, poll1.state)

        val poll2 = repo.refreshTransactionStatus(initialTxn.transactionId).getOrThrow()
        assertEquals(UpiTransactionState.SUCCESS.name, poll2.state)
        assertEquals(UpiTransactionState.SUCCESS.name, txnDao.getById(initialTxn.transactionId)?.state)
    }

    @Test
    fun insufficientBalanceReturnsU30FailedWithoutDebiting() = runTest {
        val txnDao = FakeUpiTxnDao()
        val profileDao = FakeUserProfileDao()
        val netController = NetworkSimulationController()
        val httpClient = FintechHttpClientFactory.create(netController)
        val repo = UpiRepository(
            UpiSdkClient(),
            txnDao,
            profileDao,
            server,
            httpClient,
            netController,
            FintechAnalyticsTracker()
        )

        val result = repo.payViaUpi(
            payeeVpa = "merchant@okaxis",
            payeeName = "Big Ticket",
            amountPaise = 90_000_00L, // > 25,000 initial balance
            note = "Too high",
            mpin = "4321"
        )
        assertTrue(result.isSuccess)
        val txn = result.getOrThrow()
        assertEquals(UpiTransactionState.FAILED.name, txn.state)
        assertEquals("U30", txn.responseCode)
        assertEquals(25_000_00L, profileDao.getProfile()!!.bankBalancePaise)
    }

    @Test
    fun offlineModeBlocksUpiSubmissionGracefully() = runTest {
        val txnDao = FakeUpiTxnDao()
        val profileDao = FakeUserProfileDao()
        val netController = NetworkSimulationController().apply { setOffline(true) }
        val httpClient = FintechHttpClientFactory.create(netController)
        val repo = UpiRepository(
            UpiSdkClient(),
            txnDao,
            profileDao,
            server,
            httpClient,
            netController,
            FintechAnalyticsTracker()
        )

        val result = repo.payViaUpi(
            payeeVpa = "friend@okicici",
            payeeName = "Friend",
            amountPaise = 50000L,
            note = "Dinner",
            mpin = "4321"
        )
        assertFalse(result.isSuccess)
    }

    @Test
    fun duplicateUpiSubmissionWithSameIdempotencyKeyNeverDoubleDebits() = runTest {
        val txnDao = FakeUpiTxnDao()
        val profileDao = FakeUserProfileDao()
        val netController = NetworkSimulationController()
        val httpClient = FintechHttpClientFactory.create(netController)
        val repo = UpiRepository(
            UpiSdkClient(),
            txnDao,
            profileDao,
            server,
            httpClient,
            netController,
            FintechAnalyticsTracker()
        )

        val sharedKey = "idem-duplicate-check-99"
        val first = repo.payViaUpi(
            payeeVpa = "swiggy@okicici",
            payeeName = "Swiggy",
            amountPaise = 500_00L,
            note = "Order",
            mpin = "1234",
            idempotencyKey = sharedKey
        ).getOrThrow()

        assertEquals(UpiTransactionState.SUCCESS.name, first.state)
        assertEquals(24_500_00L, profileDao.getProfile()!!.bankBalancePaise)

        // Second retry with same idempotencyKey must NOT debit again
        val second = repo.payViaUpi(
            payeeVpa = "swiggy@okicici",
            payeeName = "Swiggy",
            amountPaise = 500_00L,
            note = "Order",
            mpin = "1234",
            idempotencyKey = sharedKey
        ).getOrThrow()

        assertEquals(first.transactionId, second.transactionId)
        assertEquals(24_500_00L, profileDao.getProfile()!!.bankBalancePaise)
    }
}
