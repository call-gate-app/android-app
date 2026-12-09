package app.callgate.android.modules.server.domain

data class PostUssdRequest(
    // Nullable: Gson does not enforce Kotlin non-null types.
    val code: String?,
)

data class PostUssdResponse(
    val code: String,
    val response: String,
)
