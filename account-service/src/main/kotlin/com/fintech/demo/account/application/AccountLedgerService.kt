package com.fintech.demo.account.application

import com.fintech.demo.account.common.BusinessException
import com.fintech.demo.account.common.NotFoundException
import com.fintech.demo.account.infrastructure.AccountEntity
import com.fintech.demo.account.infrastructure.AccountRepository
import com.fintech.demo.account.infrastructure.PositionEntity
import com.fintech.demo.account.infrastructure.PositionRepository
import com.fintech.demo.common.dto.AccountDto
import com.fintech.demo.common.dto.ApplyTradeRequest
import com.fintech.demo.common.dto.PositionDto
import com.fintech.demo.common.event.TradeExecutedEvent
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 【職責】帳戶／持倉帳本：查詢、成交入帳、Demo seed。
 * 【技巧】BUY 扣現金＋加權均價；SELL 減持倉＋加現金；notional 缺省時用 price×qty。
 *         `when (side)` 取代 Java if-else 鏈；`Optional.orElseThrow { }` 直接接 Kotlin lambda。
 * 【概念】帳本是單一寫入點；Redis 只是讀側快取，寫入後由 QueryService 清 key。
 */
@Service
class AccountLedgerService(
    private val accountRepository: AccountRepository,
    private val positionRepository: PositionRepository,
) {

    /**
     * 【職責】讀取指定使用者的帳戶資料並轉為跨服務 DTO。
     * 【技巧】使用 readOnly 交易與 repository 的 userId 查詢，缺失時明確拋出 404 業務例外。
     * 【概念】帳本讀取以 userId 作資料隔離的核心索引。
     */
    @Transactional(readOnly = true)
    fun getAccount(userId: Long): AccountDto {
        val account = accountRepository.findByUserId(userId)
            .orElseThrow { NotFoundException("account not found") }
        return toAccountDto(account)
    }

    /**
     * 【職責】讀取指定使用者全部持倉並轉換為 DTO。
     * 【技巧】在 readOnly 交易中以 `map` 統一映射 entity（取代 Java stream）。
     * 【概念】持倉是帳本的衍生讀模型，不能由外部直接修改。
     */
    @Transactional(readOnly = true)
    fun listPositions(userId: Long): List<PositionDto> =
        positionRepository.findByUserId(userId).map { toPositionDto(it) }

    /**
     * 【職責】將非同步成交事件轉接為帳本入帳請求。
     * 【技巧】參數宣告為可空：Kafka 反序列化是型別系統外的邊界，仍保留 Java 版的防禦式檢查；
     *         驗證後以具名引數複製欄位到 [ApplyTradeRequest]，再共用同步入帳邏輯。
     * 【概念】事件與 HTTP 兩種輸入共用同一帳本規則可避免行為漂移。
     */
    @Transactional
    fun applyTrade(event: TradeExecutedEvent?): AccountDto {
        if (event?.userId == null) {
            throw BusinessException("invalid trade event")
        }
        return applyTrade(
            ApplyTradeRequest(
                orderId = event.orderId,
                userId = event.userId,
                symbol = event.symbol,
                side = event.side,
                quantity = event.quantity,
                price = event.price,
                notional = event.notional,
            ),
        )
    }

    /**
     * 【職責】依買賣方向更新現金與持倉並回傳最新帳戶。
     * 【技巧】先驗證交易、計算名義金額，再在單一交易中完成帳戶與持倉更新。
     * 【概念】帳本更新應是唯一寫入點，確保現金與持倉的一致性。
     */
    @Transactional
    fun applyTrade(req: ApplyTradeRequest): AccountDto {
        val trade = validateTrade(req)
        val account = accountRepository.findByUserId(trade.userId)
            .orElseThrow { NotFoundException("account not found") }
        val notional = resolveNotional(trade)

        when (trade.side) {
            "BUY" -> {
                if (account.cashBalance.compareTo(notional) < 0) {
                    throw BusinessException("insufficient cash")
                }
                account.cashBalance = account.cashBalance.subtract(notional)
                accountRepository.save(account)
                upsertBuyPosition(trade.userId, trade.symbol, trade.quantity, trade.price)
            }

            "SELL" -> {
                val pos = positionRepository.findByUserIdAndSymbol(trade.userId, trade.symbol)
                    .orElseThrow { BusinessException("no position to sell") }
                if (pos.quantity < trade.quantity) {
                    throw BusinessException("insufficient position")
                }
                pos.quantity -= trade.quantity
                positionRepository.save(pos)
                account.cashBalance = account.cashBalance.add(notional)
                accountRepository.save(account)
            }

            else -> throw BusinessException("side must be BUY or SELL")
        }
        return toAccountDto(account)
    }

    /**
     * Demo 種子：若帳戶已存在則跳過（idempotent）。
     */
    @Transactional
    fun seedAccount(userId: Long, cash: BigDecimal, currency: String) {
        if (accountRepository.findByUserId(userId).isPresent) {
            return
        }
        accountRepository.save(
            AccountEntity().apply {
                this.userId = userId
                cashBalance = cash
                this.currency = currency
            },
        )
    }

    /**
     * 【職責】冪等建立展示持倉。
     * 【技巧】用 userId 與 symbol 作存在性判斷，僅在尚未建立時保存。
     * 【概念】持倉的自然鍵是使用者與商品的組合。
     */
    @Transactional
    fun seedPosition(userId: Long, symbol: String, quantity: Int, avgPrice: BigDecimal) {
        if (positionRepository.findByUserIdAndSymbol(userId, symbol).isPresent) {
            return
        }
        positionRepository.save(
            PositionEntity().apply {
                this.userId = userId
                this.symbol = symbol
                this.quantity = quantity
                this.avgPrice = avgPrice
            },
        )
    }

    /**
     * 【職責】買入時建立或更新持倉數量及加權平均成本。
     * 【技巧】既有持倉以舊成本加新成本除以新數量，採四位 HALF_UP。
     * 【概念】平均成本是長期持倉估值與後續損益計算的基礎。
     */
    private fun upsertBuyPosition(userId: Long, symbol: String, qty: Int, price: BigDecimal) {
        val existing = positionRepository.findByUserIdAndSymbol(userId, symbol).orElse(null)
        val pos = if (existing == null) {
            PositionEntity().apply {
                this.userId = userId
                this.symbol = symbol
                quantity = qty
                avgPrice = price
            }
        } else {
            val newQty = existing.quantity + qty
            val oldCost = existing.avgPrice.multiply(BigDecimal.valueOf(existing.quantity.toLong()))
            val addCost = price.multiply(BigDecimal.valueOf(qty.toLong()))
            existing.apply {
                quantity = newQty
                avgPrice = oldCost.add(addCost).divide(BigDecimal.valueOf(newQty.toLong()), 4, RoundingMode.HALF_UP)
            }
        }
        positionRepository.save(pos)
    }

    /**
     * 【職責】驗證帳本入帳所需的使用者、商品、方向、數量與價格，並收斂為非空的 [ValidatedTrade]。
     * 【技巧】共用 DTO 欄位皆可空（對齊原 Java 包裝型別），這裡採「驗證即轉型」一次收斂，
     *         後續流程不必散落 `!!`；錯誤訊息與檢查順序與 Java 版一致。
     * 【概念】交易資料的完整性應在更新帳本前被強制保證。
     */
    private fun validateTrade(req: ApplyTradeRequest): ValidatedTrade {
        val userId = req.userId
        val symbol = req.symbol
        if (userId == null || symbol.isNullOrBlank()) {
            throw BusinessException("userId and symbol required")
        }
        val side = req.side
        if (side.isNullOrBlank()) {
            throw BusinessException("side required")
        }
        if (req.quantity <= 0) {
            throw BusinessException("quantity must be positive")
        }
        val price = req.price
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw BusinessException("price must be positive")
        }
        return ValidatedTrade(userId, symbol, side.trim().uppercase(), req.quantity, price, req.notional)
    }

    /**
     * 【職責】取得交易名義金額，缺省時依價格乘數量計算。
     * 【技巧】優先採用事件攜帶的 notional，避免不同服務重算規則產生差異。
     * 【概念】明確傳遞金額可維持跨服務事件的財務語意一致。
     */
    private fun resolveNotional(trade: ValidatedTrade): BigDecimal =
        trade.notional ?: trade.price.multiply(BigDecimal.valueOf(trade.quantity.toLong()))

    private fun toAccountDto(a: AccountEntity) = AccountDto(a.userId, a.cashBalance, a.currency)

    private fun toPositionDto(p: PositionEntity) = PositionDto(p.symbol, p.quantity, p.avgPrice)

    /**
     * 【職責】已通過驗證的入帳指令（非空欄位＋已正規化的 side）。
     * 【概念】把「可空的外部請求」與「可信的內部指令」分成兩個型別，讓帳本邏輯不再處理 null。
     */
    private data class ValidatedTrade(
        val userId: Long,
        val symbol: String,
        val side: String,
        val quantity: Int,
        val price: BigDecimal,
        val notional: BigDecimal?,
    )
}
