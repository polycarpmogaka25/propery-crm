package x1.caretaker

import x1.core.*
import x1.ui.Desk

class CaretakerDesk : Desk(Role.CARETAKER,"Site operations",listOf(Operation.listMyRequests, Operation.listMyViewings, Operation.triage, Operation.clearVacantUnit))
