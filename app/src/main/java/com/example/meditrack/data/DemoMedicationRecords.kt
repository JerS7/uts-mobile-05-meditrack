package com.example.meditrack.data

import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.util.Dates

/**
 * Simulation records for the demonstration, not real medicines or treatment instructions.
 * They are only added when the user taps "Isi data contoh" on the empty screen.
 */
fun demoMedicationRecords(date: String = Dates.today()) = listOf(
    MedicationRecord(
        id = "uts-demo-a", name = "Obat Simulasi A", scheduledTime = "08:00 AM",
        actualTime = "08:05 AM", status = DoseStatus.TAKEN, date = date,
        note = "Data simulasi: contoh dosis diminum pada pagi hari.",
    ),
    MedicationRecord(
        id = "uts-demo-b", name = "Obat Simulasi B", scheduledTime = "12:00 PM",
        actualTime = "12:10 PM", status = DoseStatus.TAKEN, date = date,
        note = "Data simulasi: contoh dosis diminum pada siang hari.",
    ),
    MedicationRecord(
        id = "uts-demo-c", name = "Obat Simulasi C", scheduledTime = "07:00 PM",
        actualTime = null, status = DoseStatus.MISSED, date = date,
        note = "Data simulasi: contoh dosis terlewat tanpa waktu aktual.",
    ),
)

/**
 * Sample-record names over time: ID to (simulation name, name used in database version 2).
 * Migration 1 to 2 renamed the first to the second; migration 2 to 3 renames them back.
 * Keep both values unchanged so either migration still finds the records it expects.
 */
internal val legacyDemoNames = mapOf(
    "uts-demo-a" to ("Obat Simulasi A" to "Paracetamol"),
    "uts-demo-b" to ("Obat Simulasi B" to "Ascorbic acid (Vitamin C)"),
    "uts-demo-c" to ("Obat Simulasi C" to "Loratadine"),
)

/** Sample-record notes in database version 2; migration 2 to 3 replaces them with the current notes. */
internal val version2DemoNotes = mapOf(
    "uts-demo-a" to "Data dummy UTS: contoh dosis diminum pada pagi hari.",
    "uts-demo-b" to "Data dummy UTS: contoh dosis diminum pada siang hari.",
    "uts-demo-c" to "Data dummy UTS: contoh dosis terlewat tanpa waktu aktual.",
)
