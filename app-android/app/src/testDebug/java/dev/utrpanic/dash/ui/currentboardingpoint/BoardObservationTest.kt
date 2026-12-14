package dev.utrpanic.dash.ui.currentboardingpoint

import com.google.gson.Gson
import dev.utrpanic.dash.data.api.GyeonggiBusApiClient
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.model.BusStopId
import dev.utrpanic.dash.domain.model.ServiceRegion
import dev.utrpanic.dash.domain.usecase.FetchUpcomingBuses
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BoardObservationTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun parallelStopsRetainTheirOwnHeaderAndBothRawPredictionSlots() = runTest {
        val secondRequested = CompletableDeferred<Unit>()
        val client = GyeonggiBusApiClient("test") { url ->
            val id = requireNotNull(url.queryParameter("stationId")).toLong()
            val predictions = if (id == 1L) {
                secondRequested.await()
                """"predictTime1":2,"predictTimeSec1":119,"predictTime2":3,"predictTimeSec2":null"""
            } else {
                secondRequested.complete(Unit)
                """"predictTime1":null,"predictTimeSec1":0,"predictTime2":0"""
            }
            """{"response":{"msgHeader":{"resultCode":0,"queryTime":"header-$id"},"msgBody":{
                "busArrivalList":{"stationId":$id,"routeId":9,"routeName":"9","staOrder":1,$predictions}
            }}}"""
        }
        val stops = listOf(1L, 2L).map { id ->
            BusStop(BusStopId.Gyeonggi(id), "정류장 $id", latitude = 37.0, longitude = 127.0)
        }
        val route = BusRoute(9, "9", ServiceRegion.GYEONGGI)
        val point = BoardingPoint("test", "테스트", stops.associateWith { setOf(route) })
        val fetch = FetchUpcomingBuses { stop, _ -> client.fetchArrivals(stop.id.stopId) }
        val captured = rows(fetch(point))
        val indexed = captured.associateBy { it.stop to it.slot }

        assertEquals(4, indexed.size)
        assertEquals(GyeonggiRawPrediction(2, 119, "header-1"), indexed.getValue("gyeonggi-1" to 1).gyeonggiRaw)
        assertEquals(GyeonggiRawPrediction(3, null, "header-1"), indexed.getValue("gyeonggi-1" to 2).gyeonggiRaw)
        assertEquals(GyeonggiRawPrediction(null, 0, "header-2"), indexed.getValue("gyeonggi-2" to 1).gyeonggiRaw)
        assertEquals(GyeonggiRawPrediction(0, null, "header-2"), indexed.getValue("gyeonggi-2" to 2).gyeonggiRaw)
        assertEquals(180L, indexed.getValue("gyeonggi-1" to 2).seconds)

        for (name in listOf("before.json", "after.json")) {
            val file = folder.newFile(name)
            file.writeText(Gson().toJson(mapOf("rows" to captured)))
            val text = comparison(file)
            assertTrue(text.contains("predictTime1 2분 · predictTimeSec1 119초\nqueryTime header-1"))
            assertTrue(text.contains("predictTime2 3분 · predictTimeSec2 없음\nqueryTime header-1"))
            assertTrue(text.contains("predictTime1 없음 · predictTimeSec1 0초\nqueryTime header-2"))
            assertTrue(text.contains("predictTime2 0분 · predictTimeSec2 없음\nqueryTime header-2"))
            assertFalse(text.contains(" ·  · "))
        }
    }

    @Test
    fun oldRecordsAndMissingHeadersDoNotInventRawValues() {
        val common = """"route":"9","source":"row","slot":1,"seconds":120"""
        val file = folder.newFile("before.json")
        file.writeText("""{"rows":[{"stop":"gyeonggi-1",$common}]}""")
        val legacy = comparison(file)
        assertTrue(legacy.contains("9번 · 120초"))
        assertTrue(legacy.contains("경기 원본 값 미기록"))
        assertFalse(legacy.contains("predictTime"))

        file.writeText("""{"rows":[{"stop":"gyeonggi-1",$common,"gyeonggiRaw":{"predictTime":2}}]}""")
        assertTrue(comparison(file).contains("predictTime1 2분 · predictTimeSec1 없음\nqueryTime 없음"))

        file.writeText("""{"rows":[{"stop":"seoul-1-1",$common,"message":"도착 예정"}]}""")
        assertEquals("9번 · 120초 · 차량 미상\n1번째 예측 · 도착 예정 · row", comparison(file))
    }
}
