package com.example.myapplication

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Tests the account validation rules: username format,
 * role-to-route mapping, login and registration checks.
 * The following tests were written with assistance from OpenAI ChatGPT when prompted with
 * "write tests for the input form for account policy"
 */
class AccountPolicyTest {

    private val saved = mapOf(
        "uid" to "uid1",
        "username" to "Camper_One",
        "role" to "camper"
    )

    @Test
    fun usernameIsTrimmed() {
        assertEquals("Camper_One", AccountPolicy.username("  Camper_One  "))
    }

    @Test
    fun usernameRejectsInvalidCharacters() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.username("bad name!")
        }
    }

    @Test
    fun usernameRejectsTooShort() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.username("ab")
        }
    }

    @Test
    fun usernameKeyIsLowercased() {
        assertEquals("camper_one", AccountPolicy.usernameKey("Camper_One"))
    }

    @Test
    fun rolesMapToRoutes() {
        assertEquals("camper", AccountPolicy.route("camper"))
        assertEquals("owner", AccountPolicy.route("campsite owner"))
        assertEquals("admin", AccountPolicy.route("admin"))
    }

    @Test
    fun unknownRoleIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.route("superuser")
        }
    }

    @Test
    fun loginSucceedsForMatchingAccount() {
        val profile = AccountPolicy.login("uid1", "camper_one", saved)

        assertEquals("uid1", profile.uid)
        assertEquals("Camper_One", profile.username)
        assertEquals("camper", profile.role)
        assertEquals("camper", profile.route)
    }

    @Test
    fun loginRejectsUnregisteredUid() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.login("uid1", "Camper_One", null)
        }
    }

    @Test
    fun loginRejectsWrongUsername() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.login("uid1", "someone_else", saved)
        }
    }

    @Test
    fun loginRejectsMismatchedUid() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.login("uid2", "Camper_One", saved)
        }
    }

    @Test
    fun registrationSucceedsForNewAccount() {
        val profile = AccountPolicy.registration(
            "uid1", "Camper_One", "camper", null, null
        )

        assertEquals("Camper_One", profile.username)
        assertEquals("camper", profile.role)
    }

    @Test
    fun registrationRejectsExistingAccount() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.registration(
                "uid1", "Camper_One", "camper", saved, null
            )
        }
    }

    @Test
    fun registrationRejectsTakenUsername() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountPolicy.registration(
                "uid1", "Camper_One", "camper", null, "uid2"
            )
        }
    }

    @Test
    fun registrationAllowsUsernameOwnedBySameUid() {
        val profile = AccountPolicy.registration(
            "uid1", "Camper_One", "camper", null, "uid1"
        )

        assertEquals("Camper_One", profile.username)
    }
}
