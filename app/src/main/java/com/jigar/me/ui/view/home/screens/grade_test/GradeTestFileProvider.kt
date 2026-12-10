package com.jigar.me.ui.view.home.screens.grade_test

import androidx.core.content.FileProvider

/**
 * Hands the certificate picture to the share sheet, authority "<applicationId>.gradetest". Its own class on purpose (like
 * WorksheetFileProvider): two providers with one class name break read grants (Gmail "Permission denied").
 */
class GradeTestFileProvider : FileProvider()
