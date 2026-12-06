package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.AppInfo

/**
 * Removes the entry kept under [AppInfo.LEGACY_TECHNICAL_NAME] with [remove], then applies [change] to the result
 * (D-095). Connecting replaces an entry from an earlier version this way, so the assistant does not get the wheel's
 * tools twice.
 */
fun withoutLegacyEntry(
    text: String?,
    remove: (text: String?, name: String) -> ConfigEdit,
    change: (String?) -> ConfigEdit,
): ConfigEdit = when (val removed = remove(text, AppInfo.LEGACY_TECHNICAL_NAME)) {
    ConfigEdit.Unreadable -> ConfigEdit.Unreadable
    is ConfigEdit.Changed -> change(removed.text)
}
