package com.example.code.model

/**
 * one entrant on a lottery waitlist
 *
 * @property lotteryId which lottery they joined
 * @property deviceId device id of the WaitlistEntry (it is just the deviceId)
 * @property status if they are waiting won lost declined or reserved
 */
class WaitlistEntry(
    val deviceId: String = "",
    val lotteryId: String="",
    var status: EntryStatus = EntryStatus.WAITING,
){

}
