package eradication.pridelasers

internal sealed class FlagPolicy {
    data object Off : FlagPolicy()
    data object Selected : FlagPolicy()
    data object Random : FlagPolicy()
    data object Rainbow : FlagPolicy()
    data class Fixed(val flagId: String) : FlagPolicy()
}
