package com.monitorwhatsapp.models

data class LoginResponse(
    val access: String,
    val refresh: String,
    val user: User
) {
    data class User(
        val id: String,
        val email: String,
        val company: String
    )
}