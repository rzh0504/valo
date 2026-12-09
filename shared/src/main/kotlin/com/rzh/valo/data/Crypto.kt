package com.rzh.valo.data

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** SHA-1 摘要（20 字节） */
fun sha1(data: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-1").digest(data)

/**
 * AES-192-CBC + PKCS7 解密，IV 取 [key] 前 16 字节。
 * 号角接口的 text/plain 响应体是 AES 加密后的 Base64 文本。
 */
fun aesCbcDecrypt(key: ByteArray, data: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(
        Cipher.DECRYPT_MODE,
        SecretKeySpec(key, "AES"),
        IvParameterSpec(key.copyOfRange(0, 16)),
    )
    return cipher.doFinal(data)
}

/** Base64（Mime 模式容忍换行） */
@OptIn(ExperimentalEncodingApi::class)
fun decodeBase64(text: String): ByteArray = Base64.Mime.decode(text.trim())

/** SHA-1 十六进制签名（号角请求头的 x-hj-sign） */
fun sha1Hex(input: String): String =
    sha1(input.encodeToByteArray()).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
