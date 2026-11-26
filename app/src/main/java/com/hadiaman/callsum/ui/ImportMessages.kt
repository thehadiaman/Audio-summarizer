package com.hadiaman.callsum.ui

import android.content.res.Resources
import com.hadiaman.callsum.R
import com.hadiaman.callsum.data.importer.ImportResult

/** One short snackbar line describing the outcome of an import. */
fun Resources.importMessage(results: List<ImportResult>): String {
    val imported = results.filterIsInstance<ImportResult.Imported>()
    val problem = results.firstOrNull { it !is ImportResult.Imported }
    return when {
        imported.isNotEmpty() && problem == null -> {
            val base = getQuantityString(R.plurals.import_done, imported.size, imported.size)
            if (imported.any { it.summarizing }) getString(R.string.import_summarising, base) else base
        }
        problem is ImportResult.Duplicate -> getString(R.string.import_duplicate, problem.name)
        problem is ImportResult.Unsupported -> getString(R.string.import_unsupported, problem.name)
        problem is ImportResult.Failed -> getString(R.string.import_failed, problem.name, problem.reason)
        else -> ""
    }
}
