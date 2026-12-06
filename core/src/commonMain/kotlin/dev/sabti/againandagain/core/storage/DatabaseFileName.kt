package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.AppInfo

/** The name of the SQLite file that holds the wheel on every device. */
const val DATABASE_FILE_NAME = "${AppInfo.TECHNICAL_NAME}.db"

/** The SQLite file's name before D-095, carried over to [DATABASE_FILE_NAME] on first use. */
const val LEGACY_DATABASE_FILE_NAME = "${AppInfo.LEGACY_TECHNICAL_NAME}.db"
