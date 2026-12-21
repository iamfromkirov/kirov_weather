package ru.kirov.weather

data class City(val name: String, private val slug: String) {
    val url get() = "https://www.gismeteo.ru/weather-$slug/now/"
}

val CITIES = listOf(
    City("Киров", "kirov-4292"),
    City("Лянгасово", "lyangasovo-12561"),
    City("Котельнич", "kotelnich-4307"),
    City("Зуевка", "zuyevka-12558"),
    City("Яр", "yar-11671"),
    City("Балезино", "balezino-11674"),
    City("Шлаковая", "peskovka-75065"),
    City("Кирс", "kirs-4452"),
    City("Мураши", "murashi-4283"),
    City("Пинюг", "pinyug-152523"),
    City("Луза", "luza-12559")
)
