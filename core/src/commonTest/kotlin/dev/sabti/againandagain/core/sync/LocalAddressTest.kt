package dev.sabti.againandagain.core.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class LocalAddressTest {
    @Test
    fun wiFiComesBeforeContainerAndVirtualMachineBridges() {
        val addresses = listOf(
            LocalAddress("docker0", "docker0", "172.17.0.1"),
            LocalAddress("br-8a9314094465", "br-8a9314094465", "172.18.0.1"),
            LocalAddress("virbr0", "virbr0", "192.168.122.1"),
            LocalAddress("wlp0s20f3", "wlp0s20f3", "192.168.3.201"),
        )

        assertEquals(
            listOf(
                "https://192.168.3.201:53217",
                "https://172.17.0.1:53217",
                "https://172.18.0.1:53217",
                "https://192.168.122.1:53217",
            ),
            syncAddresses(addresses, port = 53217),
        )
    }

    @Test
    fun windowsVirtualAdaptersAreKnownByTheirDisplayName() {
        val addresses = listOf(
            LocalAddress("eth5", "vEthernet (WSL (Hyper-V firewall))", "172.20.16.1"),
            LocalAddress("eth2", "Intel(R) Ethernet Connection", "192.168.1.20"),
        )

        assertEquals(listOf("https://192.168.1.20:1", "https://172.20.16.1:1"), syncAddresses(addresses, port = 1))
    }

    @Test
    fun realAdaptersKeepAStableOrderAndDuplicatesAreDropped() {
        val addresses = listOf(
            LocalAddress("wlan0", "wlan0", "192.168.1.30"),
            LocalAddress("eth0", "eth0", "10.0.0.5"),
            LocalAddress("eth0", "eth0", "10.0.0.5"),
        )

        assertEquals(listOf("https://10.0.0.5:9", "https://192.168.1.30:9"), syncAddresses(addresses, port = 9))
    }
}
