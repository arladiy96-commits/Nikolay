package kz.nikolay.vault
import org.junit.Assert.assertEquals
import org.junit.Test
class LedgerTest {
    @Test fun monthlyNet() {
        val items = listOf(350000L,45000L,32000L,20000L).mapIndexed { i, value ->
            Entry(0,"2026-12-18",i,value,if(i==1) 8000L else 0L,"")
        } + Entry(0,"2027-01-01",1,0,500,"")
        assertEquals(439000L,items.month("2026-12").net())
        assertEquals(-500L,items.month("2027-01").net())
        assertEquals(0L,items.month("2026-11").net())
    }
}
