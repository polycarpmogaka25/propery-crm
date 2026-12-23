package x1.agent

import x1.core.*
import x1.ui.Desk

class AgentDesk : Desk(Role.AGENT,"Lettings",listOf(Operation.listMyViewings, Operation.reserveUnit, Operation.submitListing, Operation.getUnits))
