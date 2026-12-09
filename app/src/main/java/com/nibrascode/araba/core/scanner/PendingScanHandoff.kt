package com.nibrascode.araba.core.scanner

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingScanHandoff @Inject constructor() {

  @Volatile
  private var pendingReceipt: ParsedReceiptResult? = null

  @Volatile
  private var pendingVin: ParsedVinResult? = null

  fun stageReceipt(result: ParsedReceiptResult) {
    pendingReceipt = result
  }

  fun consumeReceipt(): ParsedReceiptResult? {
    val current = pendingReceipt
    pendingReceipt = null
    return current
  }

  fun stageVin(result: ParsedVinResult) {
    pendingVin = result
  }

  fun consumeVin(): ParsedVinResult? {
    val current = pendingVin
    pendingVin = null
    return current
  }
}
