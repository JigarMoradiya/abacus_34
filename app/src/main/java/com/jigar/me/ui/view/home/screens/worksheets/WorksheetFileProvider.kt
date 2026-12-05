package com.jigar.me.ui.view.home.screens.worksheets

import androidx.core.content.FileProvider

/**
 * Hands the worksheet PDF to the share sheet (Gmail, WhatsApp, Drive ...), authority "<applicationId>.worksheets".
 *
 * Its own class on purpose: the manifest already has two providers named androidx.core.content.FileProvider (fetch +
 * ".provider"). Android finds a provider by its class name, so a read grant for one of them was checked against the
 * other and Gmail got "Permission denied" and hung (Xiaomi, 2026-12-05).
 */
class WorksheetFileProvider : FileProvider()
