package com.fintech.demo.order.config

import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.domain.Role
import com.fintech.demo.order.infrastructure.AccountEntity
import com.fintech.demo.order.infrastructure.AccountRepository
import com.fintech.demo.order.infrastructure.AuditLogEntity
import com.fintech.demo.order.infrastructure.AuditLogRepository
import com.fintech.demo.order.infrastructure.OrderEntity
import com.fintech.demo.order.infrastructure.OrderRepository
import com.fintech.demo.order.infrastructure.PositionEntity
import com.fintech.demo.order.infrastructure.PositionRepository
import com.fintech.demo.order.infrastructure.UserEntity
import com.fintech.demo.order.infrastructure.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

/**
 * 【職責】寫入串連假資料：users → accounts／orders／positions／audit_log。
 * 【技巧】密碼以 BCrypt 寫入，供 JWT 登入驗證。
 * 【概念】教學 Demo 以可講清邊界為優先。
 */
@Component
class DemoDataSeeder(
    private val userRepository: UserRepository,
    private val accountRepository: AccountRepository,
    private val orderRepository: OrderRepository,
    private val positionRepository: PositionRepository,
    private val auditLogRepository: AuditLogRepository,
    private val passwordEncoder: PasswordEncoder,
    /** B 級 Demo 帳密：來自 .env 的 DEMO_USER_PASSWORD（fintech.demo.user-password），程式不再寫死。 */
    @Value("\${fintech.demo.user-password}") private val demoPassword: String,
) : ApplicationRunner {

    /**
     * 【職責】在空資料庫建立可登入的使用者、帳戶、訂單、持倉與審計範例。
     * 【技巧】以 userRepository.count 作冪等 guard，所有種子資料在同一交易中寫入。
     * 【概念】一致的 Demo 資料可直接展示登入、下單、查帳與審計整條流程。
     */
    @Transactional
    override fun run(args: ApplicationArguments) {
        if (userRepository.count() > 0) {
            return
        }

        val trader = saveUser(TRADER1, Role.USER)
        val adminUser = saveUser(ADMIN, Role.ADMIN)

        // 初始 100000；已成交 BUY AAPL 100@150 = 15000 → 餘額 85000
        saveAccount(trader.id, BigDecimal("85000.00"))
        saveAccount(adminUser.id, BigDecimal("100000.00"))

        val filled = saveOrder(
            trader.id, "SEED-AAPL-BUY-1", "AAPL",
            OrderSide.BUY, 100, "150.0000", OrderStatus.ACCEPTED,
        )
        val pending = saveOrder(
            trader.id, "SEED-AAPL-SELL-1", "AAPL",
            OrderSide.SELL, 10, "160.0000", OrderStatus.PENDING,
        )
        val cancelled = saveOrder(
            trader.id, "SEED-TSLA-BUY-1", "TSLA",
            OrderSide.BUY, 5, "200.0000", OrderStatus.CANCELLED,
        )
        saveOrder(
            adminUser.id, "SEED-ADMIN-MSFT-1", "MSFT",
            OrderSide.BUY, 20, "300.0000", OrderStatus.PENDING,
        )

        val pos = PositionEntity()
        pos.userId = trader.id
        pos.symbol = "AAPL"
        pos.quantity = 100
        pos.avgPrice = BigDecimal("150.0000")
        positionRepository.save(pos)

        audit(
            TRADER1, "ORDER_ACCEPTED", "orders/" + filled.id,
            "BUY AAPL 100@150 → cash 85000, position AAPL 100",
        )
        audit(
            TRADER1, "ORDER_CREATED", "orders/" + pending.id,
            "PENDING SELL AAPL 10@160",
        )
        audit(
            TRADER1, "ORDER_CANCELLED", "orders/" + cancelled.id,
            "CANCELLED BUY TSLA 5@200",
        )
        audit(ADMIN, "ORDER_CREATED", "orders", "ADMIN seeded PENDING MSFT")
    }

    /**
     * 【職責】建立並保存指定角色的展示使用者。
     * 【技巧】以共用 PasswordEncoder 對固定 Demo 密碼雜湊後再保存。
     * 【概念】種子資料也應遵守正式登入使用的密碼存放規則。
     */
    private fun saveUser(username: String, role: Role): UserEntity {
        val u = UserEntity()
        u.username = username
        u.passwordHash = passwordEncoder.encode(demoPassword)
        u.role = role
        return userRepository.save(u)
    }

    /**
     * 【職責】為展示使用者建立 TWD 現金帳戶。
     * 【技巧】帳戶資料由 userId 關聯，不將展示名稱寫入帳本。
     * 【概念】帳戶是訂單成交扣款與風控現金檢查的資料基礎。
     */
    private fun saveAccount(userId: Long?, cash: BigDecimal) {
        val a = AccountEntity()
        a.userId = userId
        a.cashBalance = cash
        a.currency = "TWD"
        accountRepository.save(a)
    }

    /**
     * 【職責】建立並保存具指定狀態的展示訂單。
     * 【技巧】集中設定冪等鍵、商品、方向、價格與數量，避免 seed 欄位不一致。
     * 【概念】預置多種狀態能讓 Portal 直接展示訂單狀態機。
     */
    private fun saveOrder(
        userId: Long?,
        clientOrderId: String,
        symbol: String,
        side: OrderSide,
        qty: Int,
        price: String,
        status: OrderStatus,
    ): OrderEntity {
        val o = OrderEntity()
        o.userId = userId
        o.clientOrderId = clientOrderId
        o.symbol = symbol
        o.side = side
        o.quantity = qty
        o.price = BigDecimal(price)
        o.status = status
        return orderRepository.save(o)
    }

    /**
     * 【職責】寫入展示用審計紀錄。
     * 【技巧】以動作、資源與細節組成可查詢的 audit_log 資料。
     * 【概念】審計紀錄讓系統能回答誰在何時執行了哪項交易操作。
     */
    private fun audit(username: String, action: String, resource: String, detail: String) {
        val log = AuditLogEntity()
        log.username = username
        log.action = action
        log.resource = resource
        log.detail = detail
        auditLogRepository.save(log)
    }

    companion object {
        const val TRADER1 = "trader1"
        const val ADMIN = "admin"
    }
}
