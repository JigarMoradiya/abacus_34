package com.jigar.me

import com.jigar.me.ui.view.home.navigation.RouteNavigation
import com.jigar.me.utils.fcm.NotificationRouter
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Push screens added 2026-12-16 (admin panel + backend notification-types.js; iOS AppNavigationNotificationType):
 * worksheets, grade_test (with an optional grade 1..10 the map opens on) and certificates.
 */
class GradeTestPushRouteTest {
    private fun route(type: String, grade: String? = null) =
        NotificationRouter.screenRoute(type, mapOf("type" to type) + (grade?.let { mapOf("grade" to it) } ?: emptyMap()))

    @Test fun worksheetsOpenTheWorksheetCards() = assertEquals(RouteNavigation.WorksheetsHome.route, route("worksheets"))

    @Test fun gradeTestOpensTheMapOnTheGrade() {
        assertEquals("GradeTest?grade=3", route("grade_test", "3"))
        assertEquals("GradeTest?grade=10", route("grade_test", "10"))
    }

    @Test fun gradeTestWithoutAGoodGradeOpensTheMapAsUsual() {
        for (bad in listOf(null, "", "0", "11", "x", "2.5", "-1")) assertEquals("grade $bad", "GradeTest", route("grade_test", bad))
    }

    @Test fun certificatesOpenTheCertificatesList() = assertEquals("GradeTest?open=certificates", route("certificates"))

    @Test fun otherTypesAreNotScreensOfThisKind() = assertEquals(null, route("youtube_video"))

    @Test fun theRoutesMatchTheNavGraphPattern() {
        // navigation fills the optional values from these: plain "GradeTest" (Home tile) must keep matching
        assertEquals("GradeTest?grade={grade}&open={open}", RouteNavigation.GradeTest.route)
        assertEquals("GradeTest", RouteNavigation.GradeTest.create())
        assertEquals("GradeTest?grade=4", RouteNavigation.GradeTest.create(grade = 4))
        assertEquals("GradeTest?open=certificates", RouteNavigation.GradeTest.create(certificates = true))
    }
}
