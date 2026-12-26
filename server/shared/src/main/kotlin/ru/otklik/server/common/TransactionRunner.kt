package ru.otklik.server.common

interface TransactionRunner {
    fun <T> inTransaction(block: () -> T): T
}
