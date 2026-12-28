package kz.team.bookdiary.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** Все ошибки сети, которые различает приложение. */
sealed interface NetworkError {
    data object NoInternet : NetworkError
    data object Timeout : NetworkError
    data object TooManyRequests : NetworkError
    data class Server(val code: Int) : NetworkError
    data object BadAnswer : NetworkError
}

/** Ответ репозитория: либо значение, либо понятная ошибка. ViewModel не ловит исключения сама. */
sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Failed(val error: NetworkError) : ApiResult<Nothing>
}

/** Одно место, где исключение превращается в NetworkError. Порядок catch важен: от частного к общему. */
suspend fun <T> safeApiCall(timeoutMs: Long, call: suspend () -> T): ApiResult<T> = try {
    // У OkHttp есть таймауты на соединение и чтение, withTimeout ограничивает запрос целиком (лекция 10)
    ApiResult.Ok(withTimeout(timeoutMs) { call() })
} catch (e: TimeoutCancellationException) {
    ApiResult.Failed(NetworkError.Timeout) // подтип CancellationException, поэтому раньше него
} catch (e: CancellationException) {
    throw e // отмену корутины нельзя проглатывать
} catch (e: SocketTimeoutException) {
    ApiResult.Failed(NetworkError.Timeout) // подтип IOException, поэтому раньше него
} catch (e: IOException) {
    ApiResult.Failed(NetworkError.NoInternet)
} catch (e: HttpException) {
    ApiResult.Failed(if (e.code() == 429) NetworkError.TooManyRequests else NetworkError.Server(e.code()))
} catch (e: Exception) {
    ApiResult.Failed(NetworkError.BadAnswer)
}
