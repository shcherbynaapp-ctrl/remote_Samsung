package app.remo.tv.net

import app.remo.tv.data.Protocol
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelInfoTest {
    @Test fun classicSeries() {
        assertEquals(2015, ModelInfo.year("UE40J5500"))
        assertEquals(2013, ModelInfo.year("UE32F4000"))
        assertEquals(2010, ModelInfo.year("LE32C450"))
        assertEquals(2016, ModelInfo.year("UE49KU6400"))
        assertEquals(2021, ModelInfo.year("UE43AU7100"))
        assertEquals(2014, ModelInfo.year("UE48H6400"))
    }

    @Test fun qled() {
        assertEquals(2023, ModelInfo.year("QE55Q80C"))
        assertEquals(2022, ModelInfo.year("QN65QN90B"))
    }

    @Test fun protocols() {
        assertEquals(Protocol.LEGACY, ModelInfo.protocolForYear(2012))
        assertEquals(Protocol.ENCRYPTED, ModelInfo.protocolForYear(2015))
        assertEquals(Protocol.TIZEN, ModelInfo.protocolForYear(2016))
    }
}
