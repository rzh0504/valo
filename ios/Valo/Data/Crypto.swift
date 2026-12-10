import CommonCrypto
import CryptoKit
import Foundation

enum CryptoError: Error, LocalizedError {
    case invalidBase64
    case decryptFailed(CCCryptorStatus)

    var errorDescription: String? {
        switch self {
        case .invalidBase64:
            return "Base64 解码失败"
        case .decryptFailed(let status):
            return "AES 解密失败 (\(status))"
        }
    }
}

/// SHA-1 十六进制签名（号角请求头的 x-hj-sign）
func sha1Hex(_ input: String) -> String {
    let digest = Insecure.SHA1.hash(data: Data(input.utf8))
    return digest.map { String(format: "%02x", $0) }.joined()
}

/// Base64 解码（容忍换行与空白）
func decodeBase64(_ text: String) throws -> Data {
    let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
    guard let data = Data(base64Encoded: trimmed, options: .ignoreUnknownCharacters) else {
        throw CryptoError.invalidBase64
    }
    return data
}

/// AES-192-CBC + PKCS7 解密，IV 取 key 前 16 字节。
/// 号角接口的 text/plain 响应体是 AES 加密后的 Base64 文本。
func aesCbcDecrypt(key: Data, data: Data) throws -> Data {
    let keyBytes = Array(key)
    let ivBytes = Array(key.prefix(kCCBlockSizeAES128))
    let inputBytes = Array(data)
    var outputBytes = [UInt8](repeating: 0, count: inputBytes.count + kCCBlockSizeAES128)
    var outputLength: size_t = 0

    let status = CCCrypt(
        CCOperation(kCCDecrypt),
        CCAlgorithm(kCCAlgorithmAES),
        CCOptions(kCCOptionPKCS7Padding),
        keyBytes,
        keyBytes.count,
        ivBytes,
        inputBytes,
        inputBytes.count,
        &outputBytes,
        outputBytes.count,
        &outputLength
    )

    guard status == kCCSuccess else {
        throw CryptoError.decryptFailed(status)
    }
    return Data(outputBytes.prefix(outputLength))
}
