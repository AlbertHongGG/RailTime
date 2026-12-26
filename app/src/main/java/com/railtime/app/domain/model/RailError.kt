package com.railtime.app.domain.model

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 封閉式領域錯誤模型：將底層網路、逾時、憑證、限流與解析例外轉譯為清晰可懂的繁體中文訊息。
 */
sealed interface RailError {
    val userMessage: String

    data object SameStation : RailError {
        override val userMessage: String = "出發站與抵達站不可相同"
    }

    data object NetworkUnavailable : RailError {
        override val userMessage: String = "無法連線至網路，請確認網路狀態後重試"
    }

    data object Timeout : RailError {
        override val userMessage: String = "官方伺服器回應逾時，請稍後再試"
    }

    data class CredentialsMissing(val providerName: String) : RailError {
        override val userMessage: String = "尚未設定 $providerName API 憑證，請前往設定頁完成設定"
    }

    data class AuthFailed(val detail: String? = null) : RailError {
        override val userMessage: String = detail?.takeIf { it.isNotBlank() }
            ?: "API 憑證驗證失敗，請確認 Client ID 與 Client Secret 是否正確"
    }

    data object RateLimited : RailError {
        override val userMessage: String = "API 請求頻率已達上限，請稍後再試"
    }

    data class ServerError(val detail: String?) : RailError {
        override val userMessage: String = detail?.takeIf { it.isNotBlank() }
            ?: "官方時刻表系統暫時無法服務，請稍後再試"
    }

    data object ParseFailure : RailError {
        override val userMessage: String = "時刻表資料格式異常，請稍後重試"
    }

    data class Unknown(val causeMessage: String?) : RailError {
        override val userMessage: String = "查詢發生未預期錯誤，請稍後重試"
    }
}

/**
 * 可攜帶 [RailError] 的例外契約：
 * 讓穿越網路邊界（如 OkHttp 強制要求之 IOException）的領域錯誤能完整保留原始語意。
 */
interface RailErrorCarrier {
    val error: RailError
}

class RailException(
    override val error: RailError,
    cause: Throwable? = null
) : Exception(error.userMessage, cause), RailErrorCarrier

fun Throwable.toRailError(): RailError = when (this) {
    is RailErrorCarrier -> this.error
    is UnknownHostException -> RailError.NetworkUnavailable
    is SocketTimeoutException -> RailError.Timeout
    is IOException -> RailError.NetworkUnavailable
    is kotlinx.serialization.SerializationException -> RailError.ParseFailure
    else -> RailError.Unknown(this.message)
}
