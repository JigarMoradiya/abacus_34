package com.jigar.me

import com.jigar.me.R
import com.jigar.me.ui.view.other.contactus.viewmodels.ContactUsValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Contact Us form's rules; "Delete Account" asks only what iOS asks: name, email and a reason. */
class ContactUsValidationTest {
    private val isEmail = { e: String -> e.contains('@') && e.contains('.') }

    @Test fun `a delete request needs no phone and no long reason`() {
        val r = ContactUsValidation.check(deleteRequest = true, name = "Asha", mobile = "", email = "asha@mail.com",
            description = "Please delete", isEmail = isEmail, isPhone = { false })
        assertTrue(r.ok)
    }

    @Test fun `a delete request still needs a name, an email and a reason`() {
        val r = ContactUsValidation.check(deleteRequest = true, name = " ", mobile = "", email = "asha", description = "",
            isEmail = isEmail, isPhone = { false })
        assertEquals(R.string.delete_account_name_required, r.nameError)
        assertEquals(R.string.please_enter_valid_email_id, r.emailError)
        assertEquals(R.string.please_enter_descritpion, r.descriptionError)
        assertNull(r.mobileError)
    }

    @Test fun `the contact form keeps its phone and 50-letter rules`() {
        val r = ContactUsValidation.check(deleteRequest = false, name = "Asha", mobile = "", email = "asha@mail.com",
            description = "short", isEmail = isEmail, isPhone = { true })
        assertEquals(R.string.please_enter_mobile_number, r.mobileError)
        assertEquals(R.string.please_enter_descritpion_minimum_50, r.descriptionError)
        assertEquals(R.string.please_enter_kid_name, ContactUsValidation.check(false, "", "123", "a@b.c", "x".repeat(50), isEmail, { true }).nameError)
    }
}
