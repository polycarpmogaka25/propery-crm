package x1.tenant

import x1.core.*
import x1.ui.Desk

class TenantDesk : Desk(Role.TENANT,"My home",listOf(Operation.searchAvailable, Operation.initiate, Operation.listMyRequests, Operation.listMyViewings))
