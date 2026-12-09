package app.callgate.android.modules.server.routes

import app.callgate.android.modules.calls.CallsService
import app.callgate.android.modules.calls.UssdException
import app.callgate.android.modules.server.domain.PostUssdRequest
import app.callgate.android.modules.server.domain.PostUssdResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class UssdRoutes : KoinComponent {
    private val callsService: CallsService by inject()

    fun register(routing: Route) {
        routing.post("") {
            val code = requireNotNull(call.receive<PostUssdRequest>().code) { "code is required" }
            try {
                val response = withTimeout(TIMEOUT_MS) { callsService.sendUssd(code) }
                call.respond(HttpStatusCode.OK, PostUssdResponse(code, response))
            } catch (e: UnsupportedOperationException) {
                call.respond(HttpStatusCode.NotImplemented, mapOf("message" to e.message))
            } catch (e: UssdException) {
                call.respond(
                    HttpStatusCode.BadGateway,
                    mapOf("message" to e.message, "failureCode" to e.failureCode)
                )
            } catch (e: TimeoutCancellationException) {
                // The code may still have reached the network: the outcome is unknown, not failed.
                call.respond(
                    HttpStatusCode.GatewayTimeout,
                    mapOf("message" to "No USSD reply within ${TIMEOUT_MS / 1000} seconds")
                )
            }
        }
    }

    companion object {
        private const val TIMEOUT_MS = 30_000L
    }
}
