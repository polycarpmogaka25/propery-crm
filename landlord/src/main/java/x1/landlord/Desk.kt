package x1.landlord

import x1.core.*
import x1.ui.Desk

class LandlordDesk : Desk(Role.LANDLORD,"My portfolio",listOf(Operation.createProperty, Operation.getUnits, Operation.listOpen, Operation.invite))
