package com.fintech.demo.account.application

import com.fintech.demo.account.common.BusinessException
import com.fintech.demo.account.infrastructure.AccountEntity
import com.fintech.demo.account.infrastructure.AccountRepository
import com.fintech.demo.account.infrastructure.PositionEntity
import com.fintech.demo.account.infrastructure.PositionRepository
import com.fintech.demo.common.dto.ApplyTradeRequest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.util.Optional

/**
 * 【職責】驗證帳本服務的買賣入帳、現金餘額與持倉轉換規則。
 * 【技巧】以 Mockito 隔離 Repository，並以 mockito-kotlin `argumentCaptor` 檢查寫入的持倉內容
 *         （Kotlin 端不用 `ArgumentCaptor.forClass`，避免 `capture()` 回傳 null 撞上非空型別）。
 * 【概念】帳本是現金與持倉的唯一寫入點，測試保護其金融不變量。
 */
@ExtendWith(MockitoExtension::class)
class AccountLedgerServiceTest {

    @Mock
    private lateinit var accountRepository: AccountRepository

    @Mock
    private lateinit var positionRepository: PositionRepository

    private lateinit var service: AccountLedgerService

    @BeforeEach
    fun setUp() {
        service = AccountLedgerService(accountRepository, positionRepository)
    }

    /**
     * CASE LEDGER-001：Given 現金足夠且沒有既有持倉，When 買進入帳，Then 扣現金並建立持倉。
     */
    @Test
    fun buy_shouldDeductCashAndCreatePosition() {
        val account = account(1L, "85000.00")
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account))
        whenever(positionRepository.findByUserIdAndSymbol(1L, "AAPL")).thenReturn(Optional.empty())
        whenever(accountRepository.save(any<AccountEntity>())).thenAnswer { it.getArgument<AccountEntity>(0) }
        whenever(positionRepository.save(any<PositionEntity>())).thenAnswer { it.getArgument<PositionEntity>(0) }

        val result = service.applyTrade(buy(1L, "AAPL", 10, "150.00"))

        assertThat(result.cashBalance).isEqualByComparingTo("83500.00")
        val cap = argumentCaptor<PositionEntity>()
        verify(positionRepository).save(cap.capture())
        assertThat(cap.firstValue.quantity).isEqualTo(10)
        assertThat(cap.firstValue.avgPrice).isEqualByComparingTo("150.00")
    }

    /**
     * CASE LEDGER-002：Given 足額既有持倉，When 賣出入帳，Then 減少持倉並增加現金。
     */
    @Test
    fun sell_shouldReducePositionAndAddCash() {
        val account = account(1L, "85000.00")
        val pos = position(1L, "AAPL", 100, "150.00")
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account))
        whenever(positionRepository.findByUserIdAndSymbol(1L, "AAPL")).thenReturn(Optional.of(pos))
        whenever(accountRepository.save(any<AccountEntity>())).thenAnswer { it.getArgument<AccountEntity>(0) }
        whenever(positionRepository.save(any<PositionEntity>())).thenAnswer { it.getArgument<PositionEntity>(0) }

        val result = service.applyTrade(sell(1L, "AAPL", 10, "160.00"))

        assertThat(result.cashBalance).isEqualByComparingTo("86600.00")
        assertThat(pos.quantity).isEqualTo(90)
    }

    /**
     * CASE LEDGER-003：Given 現金不足，When 買進入帳，Then 拋出商業例外。
     */
    @Test
    fun buy_insufficientCash_shouldFail() {
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account(1L, "100.00")))
        assertThatThrownBy { service.applyTrade(buy(1L, "AAPL", 10, "150.00")) }
            .isInstanceOf(BusinessException::class.java)
            .hasMessageContaining("insufficient cash")
    }

    /**
     * CASE LEDGER-004：Given Repository 回傳持倉實體，When 查詢持倉，Then 映射為 DTO。
     */
    @Test
    fun LEDGER_004_listPositions_shouldMapEntities() {
        whenever(positionRepository.findByUserId(1L)).thenReturn(listOf(position(1L, "AAPL", 100, "150")))
        val list = service.listPositions(1L)
        assertThat(list).hasSize(1)
        assertThat(list.first().symbol).isEqualTo("AAPL")
    }

    /**
     * CASE ACCOUNT-001：Given 種子帳戶，When getAccount，Then 回傳現金 85000。
     */
    @Test
    fun ACCOUNT_001_getAccount_shouldMapSeedCash() {
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account(1L, "85000.00")))
        val dto = service.getAccount(1L)
        assertThat(dto.userId).isEqualTo(1L)
        assertThat(dto.cashBalance).isEqualByComparingTo("85000.00")
    }

    private fun account(userId: Long, cash: String) = AccountEntity().apply {
        this.userId = userId
        cashBalance = BigDecimal(cash)
        currency = "TWD"
    }

    private fun position(userId: Long, symbol: String, qty: Int, avg: String) = PositionEntity().apply {
        this.userId = userId
        this.symbol = symbol
        quantity = qty
        avgPrice = BigDecimal(avg)
    }

    private fun buy(userId: Long, symbol: String, qty: Int, price: String): ApplyTradeRequest {
        val unitPrice = BigDecimal(price)
        return ApplyTradeRequest(
            orderId = 99L,
            userId = userId,
            symbol = symbol,
            side = "BUY",
            quantity = qty,
            price = unitPrice,
            notional = unitPrice.multiply(BigDecimal.valueOf(qty.toLong())),
        )
    }

    private fun sell(userId: Long, symbol: String, qty: Int, price: String) =
        buy(userId, symbol, qty, price).copy(side = "SELL")
}
