package com.example.security

/**
 * Security boundary guardrail that prevents accidental leaking of raw passwords,
 * private keys, or API secrets into cloud LLM prompts or local AI memory.
 */
object PromptGuardrail {

    private val sensitivePatterns = listOf(
        Regex("(?i)(?:password|passwd|pwd|passcode|pin)\\s*(?:is|=|:)\\s*\\S{4,}"),
        Regex("(?i)my\\s+(?:password|passcode|cvv|otp)\\s+(?:is\\s+)?\\S+"),
        Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
        Regex("\\b(?:AIza[0-9A-Za-z\\-_]{20,}|sk-[0-9A-Za-z]{20,}|ghp_[0-9A-Za-z]{20,})\\b")
    )

    fun containsPotentialSecret(text: String): Boolean {
        return sensitivePatterns.any { it.containsMatchIn(text) }
    }

    fun warningMessage(): String =
        "For your security, Arthur blocked sending this message to the cloud AI because it looks like it contains a password, key, or credential. Store it safely in the biometric Password Vault instead."
}
