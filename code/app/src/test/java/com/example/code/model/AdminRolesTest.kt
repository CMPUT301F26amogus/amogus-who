package com.example.code.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// see [25.a] in Citation.md
/**
 * tests the rules for an admin also being a campsite owner or entrant (US 03.11.01)
 * saving the roles goes to firestore so thats tested in the app
 */
class AdminRolesTest {
    private fun admin() = User(deviceId = "admin", name = "Ada Admin", role = Role.ADMIN)

    @Test
    fun adminCanAlsoBeAnOwner() {
        val user = admin()
        user.addRoleAsAdmin(Role.OWNER)
        assertTrue(user.hasRole(Role.OWNER))
        assertTrue(user.hasRole(Role.ADMIN))
    }

    @Test
    fun adminCanBeAnOwnerAndAnEntrant() {
        val user = admin()
        user.addRoleAsAdmin(Role.OWNER)
        user.addRoleAsAdmin(Role.ENTRANT)
        assertEquals(setOf(Role.ADMIN, Role.OWNER, Role.ENTRANT), user.roles.toSet())
    }

    @Test
    fun addingARoleTwiceDoesNothing() {
        val user = admin()
        user.addRoleAsAdmin(Role.ENTRANT)
        user.addRoleAsAdmin(Role.ENTRANT)
        assertEquals(2, user.roles.size)
    }

    @Test
    fun adminCanStopBeingAnOwnerAndStaysAdmin() {
        val user = admin()
        user.addRoleAsAdmin(Role.OWNER)
        user.removeRoleAsAdmin(Role.OWNER)
        assertFalse(user.hasRole(Role.OWNER))
        assertEquals(listOf(Role.ADMIN), user.roles)
    }

    @Test
    fun removingARoleTheyDontHaveDoesNothing() {
        val user = admin()
        user.removeRoleAsAdmin(Role.ENTRANT)
        assertEquals(listOf(Role.ADMIN), user.roles)
    }

    @Test
    fun adminCantRemoveTheirOwnAdminRole() {
        val user = admin()
        user.addRoleAsAdmin(Role.OWNER)
        assertThrows(IllegalArgumentException::class.java) { user.removeRoleAsAdmin(Role.ADMIN) }
        assertTrue(user.hasRole(Role.ADMIN))
    }

    @Test
    fun adminRoleCantBeAddedThisWay() {
        assertThrows(IllegalArgumentException::class.java) { admin().addRoleAsAdmin(Role.ADMIN) }
    }

    @Test
    fun nonAdminCantAddRoles() {
        val entrant = User(deviceId = "e", name = "Eve Entrant", role = Role.ENTRANT)
        assertThrows(IllegalStateException::class.java) { entrant.addRoleAsAdmin(Role.OWNER) }
        assertFalse(entrant.hasRole(Role.OWNER))
    }

    @Test
    fun nonAdminCantRemoveRoles() {
        val owner = User(deviceId = "o", name = "Oscar Owner", roles = setOf(Role.OWNER, Role.ENTRANT))
        assertThrows(IllegalStateException::class.java) { owner.removeRoleAsAdmin(Role.ENTRANT) }
        assertTrue(owner.hasRole(Role.ENTRANT))
    }
}
