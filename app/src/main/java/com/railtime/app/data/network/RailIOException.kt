package com.railtime.app.data.network

import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailErrorCarrier
import java.io.IOException

/**
 * 專供 OkHttp Interceptor 邊界使用的領域錯誤包裝例外：
 * 繼承 [IOException] 以符合 OkHttp `AsyncCall` 契約（防止未捕捉例外造成 Dispatcher 閃退），
 * 並實作 [RailErrorCarrier] 確保上層 `toRailError()` 能精準還原原始領域錯誤語意。
 */
class RailIOException(
    override val error: RailError,
    cause: Throwable? = null
) : IOException(error.userMessage, cause), RailErrorCarrier
