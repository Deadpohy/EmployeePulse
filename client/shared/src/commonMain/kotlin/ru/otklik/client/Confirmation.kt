package ru.otklik.client

data class Confirmation(val title: String, val description: String, val action: String, val accept: () -> Unit)
