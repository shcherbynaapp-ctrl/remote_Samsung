package app.remo.tv.net

import app.remo.tv.data.Protocol

/** Guesses the model year from a Samsung model code such as UE40J5500 or QE55Q80C. */
object ModelInfo {
    private val seriesYear = mapOf(
        "C" to 2010, "D" to 2011, "E" to 2012, "F" to 2013, "H" to 2014, "J" to 2015,
        "K" to 2016, "M" to 2017, "N" to 2018, "R" to 2019, "T" to 2020,
        "AU" to 2021, "BU" to 2022, "CU" to 2023, "DU" to 2024, "FU" to 2025,
    )
    private val qledSuffix = mapOf(
        "R" to 2019, "T" to 2020, "A" to 2021, "B" to 2022, "C" to 2023, "D" to 2024, "F" to 2025,
    )

    // e.g. UE40J5500, UN55KU6300, UE43AU7100, LE32C450
    private val classic = Regex("^(?:UE|UN|UA|UH|UM|UF|LE|LN|LA|PS|PN|PE|PA|GU|KU|HG)(\\d{2})([A-Z]{1,2})\\d")
    // e.g. QE55Q80C, QN65QN90B, GQ55Q70T, QE65S95D
    private val qled = Regex("^(?:QE|QN|QA|GQ|KQ)(\\d{2})(?:Q|QN|S|LS)[0-9]{1,3}([A-Z])")
    private val qledOld = Regex("^(?:QE|QN|QA|GQ)(\\d{2})Q\\d[A-Z]")

    fun year(model: String?): Int? {
        val m = model?.trim()?.uppercase()?.replace(" ", "") ?: return null
        classic.find(m)?.let { r ->
            val letters = r.groupValues[2]
            return seriesYear[letters] ?: seriesYear[letters.take(1)]
        }
        qled.find(m)?.let { r -> qledSuffix[r.groupValues[2]]?.let { return it } }
        if (qledOld.containsMatchIn(m)) return 2018
        return null
    }

    fun protocolForYear(year: Int?): Protocol? = when {
        year == null -> null
        year <= 2013 -> Protocol.LEGACY
        year <= 2015 -> Protocol.ENCRYPTED
        else -> Protocol.TIZEN
    }
}
