package com.example.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.PersonWithBalance
import java.io.File

object ShareUtils {

    fun shareUdharWhatsAppReminder(
        context: Context,
        person: PersonWithBalance,
        currency: CurrencyOption,
        dateFormat: DateFormatPattern,
        language: AppLanguage
    ) {
        val amountText = Formatting.formatCurrency(person.absoluteOutstandingPaise, currency)
        val duePart = person.person.dueDateMillis?.let {
            val formatted = Formatting.formatDate(it, dateFormat)
            if (language == AppLanguage.HINDI) "\nदेय तिथि: $formatted" else "\nDue Date: $formatted"
        }.orEmpty()

        val message = if (language == AppLanguage.HINDI) {
            if (person.currentOutstandingPaise >= 0) {
                "नमस्ते ${person.person.name},\nमेरा पर्सनल हिसाब रिमाइंडर: आपका कुल बकाया (लेना है) $amountText है।$duePart\nकृपया सुविधा अनुसार भुगतान करें। धन्यवाद!"
            } else {
                "नमस्ते ${person.person.name},\nमेरा पर्सनल हिसाब नोट: मेरा बकाया (देना है) $amountText है।$duePart"
            }
        } else {
            if (person.currentOutstandingPaise >= 0) {
                "Hello ${person.person.name},\nFriendly payment reminder from My Personal Hisab: your current outstanding balance is $amountText.$duePart\nThank you!"
            } else {
                "Hello ${person.person.name},\nAccount note from My Personal Hisab: payable balance is $amountText.$duePart"
            }
        }

        val cleanedPhone = person.person.mobileNumber.filter { it.isDigit() }
        val waIntent = if (cleanedPhone.length >= 10) {
            val fullPhone = if (cleanedPhone.length == 10) "91$cleanedPhone" else cleanedPhone
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$fullPhone?text=${Uri.encode(message)}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
            }
        }

        val fallback = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            },
            "Share Payment Reminder"
        )

        runCatching {
            context.startActivity(waIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            context.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openAttachmentFile(context: Context, localPath: String, mimeType: String) {
        val file = File(localPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            shareFile(context, file, mimeType, file.name)
        }
    }
}
