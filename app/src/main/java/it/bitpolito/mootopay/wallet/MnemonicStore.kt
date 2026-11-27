package it.bitpolito.mootopay.wallet

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Keystore-backed encrypted storage for the wallet mnemonic and backup verification flag. */
class MnemonicStore(context: Context) {

    private val prefs = EncryptedSharedPreferences.create(
        context,
        FILE_NAME,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun get(): String? = prefs.getString(KEY_MNEMONIC, null)

    fun put(mnemonic: String, backedUp: Boolean = false) {
        check(
            prefs.edit()
                .putString(KEY_MNEMONIC, mnemonic)
                .putBoolean(KEY_BACKED_UP, backedUp)
                .commit()
        ) { "Could not store wallet" }
    }

    fun exists(): Boolean = get() != null

    fun isBackedUp(): Boolean = prefs.getBoolean(KEY_BACKED_UP, false)

    fun markBackedUp() {
        check(prefs.edit().putBoolean(KEY_BACKED_UP, true).commit()) {
            "Could not save backup status"
        }
    }

    fun clear() {
        check(
            prefs.edit()
                .remove(KEY_MNEMONIC)
                .remove(KEY_BACKED_UP)
                .commit()
        ) { "Could not remove wallet recovery data" }
    }

    private companion object {
        const val FILE_NAME = "bark_wallet_secret"
        const val KEY_MNEMONIC = "mnemonic"
        const val KEY_BACKED_UP = "backed_up"
    }
}
