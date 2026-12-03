package vn.toan6.app.data

import java.security.MessageDigest
import java.security.SecureRandom

/** Băm mã PIN phụ huynh (SHA-256 lặp, có muối). Không lưu mã PIN gốc. */
object Pin {
    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    fun hash(pin: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        var h = (salt + ":" + pin).toByteArray()
        repeat(5000) { h = md.digest(h + salt.toByteArray()) }
        return h.joinToString("") { "%02x".format(it) }
    }
    fun check(p: ProfileEntity, pin: String) = hash(pin, p.pinSalt) == p.pinHash
    fun valid(pin: String) = pin.length == 4 && pin.all { it.isDigit() }
}
