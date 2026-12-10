package com.slickboss.raffledrawswagdeciderapp.model

data class ParsedTable(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>
)
