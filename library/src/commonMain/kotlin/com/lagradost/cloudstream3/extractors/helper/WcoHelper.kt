package com.lagradost.cloudstream3.extractors.helper

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.app
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class WcoHelper {
    companion object {
        private const val BACKUP_KEY_DATA = "github_keys_backup"

        @Serializable
        data class ExternalKeys(
            @JsonProperty("wco_key") @SerialName("wco_key") val wcoKey: String? = null,
            @JsonProperty("wco_cipher_key") @SerialName("wco_cipher_key") val wcocipher: String? = null,
        )

        @Serializable
        data class NewExternalKeys(
            @JsonProperty("cipherKey") @SerialName("cipherKey") val cipherkey: String? = null,
            @JsonProperty("encryptKey") @SerialName("encryptKey") val encryptKey: String? = null,
            @JsonProperty("mainKey") @SerialName("mainKey") val mainKey: String? = null,
        )

        private const val KEYS_COMMIT_HASH = "8f0376dcbefb177d4c2ce670a4a5eb23b7ff9c85"
        private const val DOCS_KEYS_COMMIT_HASH = "6f654b0d069b2d8f7ce19c1e2e4efbd94e1e3ecb"
        private var keys: ExternalKeys? = null
        private var newKeys: NewExternalKeys? = null
        private suspend fun getKeys() {
            keys = keys
                ?: app.get("https://raw.githubusercontent.com/reduplicated/Cloudstream/$DOCS_KEYS_COMMIT_HASH/docs/keys.json")
                    .parsedSafe<ExternalKeys>()
        }

        suspend fun getWcoKey(): ExternalKeys? {
            getKeys()
            return keys
        }

        private suspend fun getNewKeys() {
            newKeys = newKeys
                ?: app.get("https://raw.githubusercontent.com/chekaslowakiya/BruhFlow/$KEYS_COMMIT_HASH/keys.json")
                    .parsedSafe<NewExternalKeys>()
        }

        suspend fun getNewWcoKey(): NewExternalKeys? {
            getNewKeys()
            return newKeys
        }
    }
}
