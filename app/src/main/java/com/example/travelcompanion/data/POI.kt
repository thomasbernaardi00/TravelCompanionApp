package com.example.travelcompanion.data

data class POI (
    val id: String,
    val lat: Double,
    val lng: Double,
    val radius: Float,
    val title: String
)

// POI fissi
val POI_LIST = listOf(
    // Bologna
    POI(
        id = "Piazza Maggiore (Bologna)",
        lat = 44.4938,
        lng = 11.3430,
        radius = 200f,
        title = "Piazza Maggiore (Bologna)"
    ),
    POI(
        id = "Due Torri (Bologna)",
        lat = 44.4941,
        lng = 11.3463,
        radius = 150f,
        title = "Due Torri (Bologna)"
    ),
    POI(
        id = "Stazione Centrale (Bologna)",
        lat = 44.5050,
        lng = 11.3430,
        radius = 200f,
        title = "Stazione Centrale (Bologna)"
    ),

    //  POI italiani
    POI(
        id = "Colosseo (Roma)",
        lat = 41.8902,
        lng = 12.4922,
        radius = 200f,
        title = "Colosseo (Roma)"
    ),
    POI(
        id = "Duomo di Milano",
        lat = 45.4642,
        lng = 9.1919,
        radius = 200f,
        title = "Duomo di Milano"
    ),
    POI(
        id = "Piazza San Marco (Venezia)",
        lat = 45.4340,
        lng = 12.3380,
        radius = 200f,
        title = "Piazza San Marco (Venezia)"
    )
)

//nella useremmo i luoghi dati dalle API di google
//Qui  si possono aggiungere i POI dei vari luoghi manualmente