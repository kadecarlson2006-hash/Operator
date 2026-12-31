package com.operator.backend

import com.operator.backend.security.AccessPolicy
import io.ktor.server.application.Application

/** Lets the in-process test client in. What the real gate refuses is AccessGateTest's business. */
private object OpenAccess : AccessPolicy(token = null) {
    override fun allows(remoteAddress: String, hostHeader: String?, origin: String?, authorization: String?) = true
}

fun Application.openModule(deps: BackendDependencies) = operatorModule(deps, OpenAccess)
