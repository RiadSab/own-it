package dev.sabti.againandagain.core.sync

/**
 * An IPv4 address of this computer and the network interface that has it.
 *
 * @property interfaceName the system's short name, such as `wlan0`, `en0` or `docker0`.
 * @property displayName the longer name some systems give, such as `vEthernet (WSL)` on Windows.
 */
data class LocalAddress(val interfaceName: String, val displayName: String, val ip: String)

/**
 * Lists the sync server's addresses with the computer's Wi-Fi and Ethernet first (D-091). Container, virtual machine
 * and VPN interfaces come last: a phone cannot reach them, and it tries the QR code's addresses in this order.
 */
fun syncAddresses(addresses: List<LocalAddress>, port: Int): List<String> = addresses
    .sortedWith(compareBy<LocalAddress> { it.isVirtual() }.thenBy { it.ip })
    .map { "https://${it.ip}:$port" }
    .distinct()

private fun LocalAddress.isVirtual(): Boolean =
    VIRTUAL_NAME_PREFIXES.any { interfaceName.startsWith(it, ignoreCase = true) } ||
        VIRTUAL_DISPLAY_NAMES.any { displayName.contains(it, ignoreCase = true) }

// Docker, libvirt, VirtualBox, VMware, LXC, Podman and Kubernetes bridges, and VPN tunnels.
private val VIRTUAL_NAME_PREFIXES = listOf(
    "docker", "br-", "virbr", "veth", "vboxnet", "vmnet", "lxc", "lxd", "podman", "cni", "flannel",
    "tun", "tap", "utun", "wg", "tailscale", "zt",
)

// Windows names its Hyper-V, WSL and virtual machine adapters this way.
private val VIRTUAL_DISPLAY_NAMES = listOf("vEthernet", "Hyper-V", "VirtualBox", "VMware", "TAP-", "WireGuard")
