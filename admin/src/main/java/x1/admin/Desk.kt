package x1.admin

import x1.core.*
import x1.ui.Desk

class AdminDesk : Desk(Role.ADMIN,"Administration",listOf(Operation.overview, Operation.invite, Operation.createProperty, Operation.list_1))
