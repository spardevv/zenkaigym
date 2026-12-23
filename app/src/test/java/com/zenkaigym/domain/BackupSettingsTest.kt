package com.zenkaigym.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSettingsTest {
    @Test fun vaiEVoltaSemPerderNada() {
        val s = BackupSettings(ThemeMode.DARK, AppStyle.KAWAII, WeekStart.SUNDAY, AppLanguage.PT, false, 90, true, false)
        assertEquals(s, BackupSettings.decode(s.encode()))
    }

    @Test fun ignoraOQueNaoConhece() {
        val s = BackupSettings.decode("tema=NEON\nestilo=ISEKAI\r\nnovidade=1\nlixo\ndescanso=7\ntela_acesa=talvez\nlembretes=true")
        assertEquals(BackupSettings(style = AppStyle.ISEKAI, reminders = true), s)
        assertEquals(BackupSettings(), BackupSettings.decode(""))
    }

    @Test fun lembreteDeBackupACadaTrintaDias() {
        assertFalse(BackupReminder.due(today = 1000, firstDay = 1000, lastExport = -1, snoozed = -1))
        assertFalse(BackupReminder.due(1029, 1000, -1, -1))
        assertTrue(BackupReminder.due(1030, 1000, -1, -1))
        assertFalse(BackupReminder.due(1030, 1000, lastExport = 1010, snoozed = -1))
        assertTrue(BackupReminder.due(1040, 1000, lastExport = 1010, snoozed = -1))
        assertFalse(BackupReminder.due(1040, 1000, lastExport = 1010, snoozed = 1035))
        assertTrue(BackupReminder.due(1065, 1000, lastExport = 1010, snoozed = 1035))
    }
}
