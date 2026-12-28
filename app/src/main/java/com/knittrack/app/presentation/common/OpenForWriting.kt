package com.knittrack.app.presentation.common

import android.content.ContentResolver
import android.net.Uri
import java.io.OutputStream

/** Открывает файл для записи с начала. Без `t` от прежнего, более длинного файла остался бы хвост. */
internal fun ContentResolver.openForWriting(uri: Uri): OutputStream? = openOutputStream(uri, "wt")
