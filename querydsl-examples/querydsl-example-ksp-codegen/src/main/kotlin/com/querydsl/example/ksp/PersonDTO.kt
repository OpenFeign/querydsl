package com.querydsl.example.ksp

import fluentq.core.annotations.QueryProjection

data class PersonClassConstructorDTO @QueryProjection constructor(
    val id: Int,
    val name: String,
)

@QueryProjection
data class PersonClassDTO (val id: Int, val name: String)
