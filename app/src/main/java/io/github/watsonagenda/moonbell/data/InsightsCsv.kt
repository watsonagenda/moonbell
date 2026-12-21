package io.github.watsonagenda.moonbell.data

import io.github.watsonagenda.moonbell.domain.InsightsReport
import java.time.format.DateTimeFormatter

/**
 * One row per confirmed night. ASCII header so spreadsheets and scripts can
 * open it everywhere; values may contain Chinese app labels and are escaped.
 */
object InsightsCsv {

    private val DATE = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIMESTAMP = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun render(report: InsightsReport): String {
        val builder = StringBuilder()
        builder.append('﻿')
        builder.append("night,confirmed_at,delay_minutes,borrowed_minutes,nudges,top_app,experiment")
        builder.append("\r\n")
        val experiment = report.experiment?.experiment
        report.nights.forEach { night ->
            val inExperiment = experiment != null &&
                !night.night.isBefore(experiment.start) &&
                !night.night.isAfter(experiment.end)
            builder.append(DATE.format(night.night))
            builder.append(',')
            builder.append(TIMESTAMP.format(night.ackedAt))
            builder.append(',')
            builder.append(night.delayMinutes)
            builder.append(',')
            builder.append(night.borrowedMinutes)
            builder.append(',')
            builder.append(night.nudgeCount)
            builder.append(',')
            builder.append(escape(night.topApp))
            builder.append(',')
            builder.append(if (inExperiment) "experiment" else "")
            builder.append("\r\n")
        }
        return builder.toString()
    }

    // A cell beginning with one of these would run as a formula when the export
    // is opened in Excel/WPS; the leading tick makes the spreadsheet treat it as text.
    private val FORMULA_LEADS = charArrayOf('=', '+', '-', '@', '\t', '\r')

    private fun escape(value: String?): String {
        if (value.isNullOrBlank()) return ""
        val safe = if (value[0] in FORMULA_LEADS) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return safe
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}
