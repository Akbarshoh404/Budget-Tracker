package uz.angrykitten.pulchi.ui.screens.budgets

/**
 * Overall monthly budget rules (all amounts in base-currency minor units).
 *
 * The overall budget (UserPreferences.overallBudgetMinor) is the user's spending cap for the whole
 * month. When it isn't set, the month's budget is simply the sum of the category limits, as before.
 */
object OverallBudget {

    /** The month's total budget: the overall budget when set (> 0), else the sum of category limits. */
    fun effectiveTotal(overallMinor: Long, categoryLimitsMinor: Long): Long =
        if (overallMinor > 0L) overallMinor else categoryLimitsMinor.coerceAtLeast(0L)

    /**
     * How much of the overall budget isn't assigned to any category limit
     * (negative = the category limits add up to more than the overall budget). 0 when no overall budget.
     */
    fun unallocated(overallMinor: Long, categoryLimitsMinor: Long): Long =
        if (overallMinor > 0L) overallMinor - categoryLimitsMinor else 0L

    /** Spent share of [totalMinor] clamped to 0..1 (0 when there's no budget). */
    fun progress(spentMinor: Long, totalMinor: Long): Float =
        if (totalMinor > 0L) (spentMinor.toFloat() / totalMinor.toFloat()).coerceIn(0f, 1f) else 0f
}
