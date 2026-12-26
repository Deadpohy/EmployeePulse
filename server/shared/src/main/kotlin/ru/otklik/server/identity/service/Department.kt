package ru.otklik.server.identity.service

data class Department(val id: Long, val name: String, val parentId: Long?, val headId: Long?)
