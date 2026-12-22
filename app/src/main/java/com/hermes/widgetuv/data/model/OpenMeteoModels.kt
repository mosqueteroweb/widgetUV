package com.hermes.widgetuv.data.model

// Everything is nullable: Gson leaves out what the answer does not bring, whatever the Kotlin type says.

data class OpenMeteoResponse(val timezone: String?, val hourly: OpenMeteoHourly?)

data class OpenMeteoHourly(val time: List<String>?, val uv_index: List<Double?>?)

data class OpenMeteoPlaces(val results: List<OpenMeteoPlace>?)

data class OpenMeteoPlace(
    val name: String?,
    val admin1: String?,
    val country: String?,
    val latitude: Double?,
    val longitude: Double?
)
