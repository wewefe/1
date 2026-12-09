package com.kingfisheruav.uavbase

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }


    @Test
    fun jsonSubstr() {
        val a = "47,\"snr\":0,\"ver\":17,\"err\":0}"
        val b = "\u0006   \u0006   \u0006   \u0006   \u0006   \u0006jwD{\"base\":\"41,1853,19.9413542,50.0313218,0.00,193.6,0,253.763,260.1,50,27,0,0,0,0,0\",\"ch4\":[0],\"cd\":[2503],\"dc\":84         ,\"temp\":47,\"snr\":0,\"ver\":17,\"err\":0}"


        val c = "\u0006   \u0006   \u0006   \u0006   \u0006jwD{\"base\":\"41,1854,19.9413537,50.0313218,0.00,193.6,0,253.762,260.2,50,29,0,0,0,0,0\",\"ch4\":[0],\"cd\":[2486],\"dc\":84         ,\"temp\":47,\"snr\":0,\"ver\":17,\"err\":0}"

        val a1 = a.indexOf("{")
        val b1 = b.indexOf("{")
        val c1 = c.indexOf("{")

        val an = if(a1 < 0) "" else a.substring(a1)
        val bn = if(b1 < 0) "" else b.substring(b1)
        val cn = if(c1 < 0) "" else c.substring(c1)
        System.out.println(an)
        System.out.println(bn)
        System.out.println(cn)
    }

    @Test
    fun handleBaseInfoStrTest() {
        var jsonInfo = "{\"base\":\"15,735,0.0000000,0.0000000,0.00,127.3,0,0.000,0.0,0,0,0,0,0,0,0\",\"ch4\":[0],\"cd\":[0],\"dc\":0,\"temp\":0,\"snr\":0,\"ver\":0,\"err\":0,\"attitude\":\"127.2,-0.2,1.1,0.0,0.0,0.0\"}"

        var parts = jsonInfo.split("\":\"", limit = 2)
        if (parts.size == 2) {
            // 处理后续数据
            var parts2 = parts[1].split("\",\"", limit = 2)
            if (parts2.size == 2) {
                // 基础数据
                var baseInfoParts = parts2[0].split(",").toMutableList()
                System.out.println(baseInfoParts)

            }
        }
    }
}