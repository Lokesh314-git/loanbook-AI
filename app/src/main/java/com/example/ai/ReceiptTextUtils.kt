package com.example.ai

import java.security.MessageDigest

internal fun normalizeReceiptText(input: String): String {
    return input
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .joinToString("\n") { line ->
            line.trim()
                .replace(Regex("\\s+"), " ")
        }
        .trim()
}

internal fun fixCommonOcrDigitConfusions(input: String): String {
    return input
        .replace('O', '0')
        .replace('o', '0')
        .replace('l', '1')
        .replace('I', '1')
        .replace('S', '5')
        .replace('B', '8')
}

internal fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}

