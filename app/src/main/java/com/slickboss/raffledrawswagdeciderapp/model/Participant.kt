package com.slickboss.raffledrawswagdeciderapp.model

import java.util.UUID

data class Participant(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isSelected: Boolean = false
)
