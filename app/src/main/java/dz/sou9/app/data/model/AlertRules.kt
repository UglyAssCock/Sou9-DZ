package dz.sou9.app.data.model

object AlertRules {
    /**
     * Next state of an alert given today's best price. An alert fires once when the price
     * reaches the target, and re-arms when the price goes back above it.
     */
    fun evaluate(alert: PriceAlert, price: Long, now: Long): PriceAlert = when {
        price <= alert.targetPrice && alert.triggeredAt == null -> alert.copy(lastSeenPrice = price, triggeredAt = now)
        price > alert.targetPrice -> alert.copy(lastSeenPrice = price, triggeredAt = null)
        else -> alert.copy(lastSeenPrice = price)
    }

    /** True when [evaluate] moved the alert into the triggered state, i.e. a notification is due. */
    fun justTriggered(before: PriceAlert, after: PriceAlert) = before.triggeredAt == null && after.triggeredAt != null
}
