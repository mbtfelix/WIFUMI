package com.zykrave.wifumi.domain.math

/**
 * Bundled offline IEEE OUI (first 3 octets of MAC/BSSID) vendor prefix table.
 * Zero network queries required for vendor identification.
 */
object OuiDatabase {

    private val prefixMap: Map<String, String> = mapOf(
        // TP-Link
        "00:1D:0F" to "TP-Link", "14:CC:20" to "TP-Link", "50:C7:BF" to "TP-Link",
        "60:E3:27" to "TP-Link", "74:DA:88" to "TP-Link", "98:DA:C4" to "TP-Link",
        "B0:BE:76" to "TP-Link", "C0:25:E9" to "TP-Link", "D8:0D:17" to "TP-Link",
        "E8:DE:27" to "TP-Link", "F4:F2:6D" to "TP-Link", "AC:84:C6" to "TP-Link",
        // Netgear / Orbi
        "00:1E:2A" to "NETGEAR", "20:4E:7F" to "NETGEAR", "28:C6:8E" to "NETGEAR",
        "44:94:FC" to "NETGEAR", "6C:B0:CE" to "NETGEAR", "A0:21:B7" to "NETGEAR",
        "C4:04:15" to "NETGEAR", "E0:46:9A" to "NETGEAR", "9C:3D:CF" to "NETGEAR",
        // ASUS
        "04:92:26" to "ASUS", "10:BF:48" to "ASUS", "1C:87:2C" to "ASUS",
        "2C:FD:A1" to "ASUS", "38:D5:47" to "ASUS", "50:46:5D" to "ASUS",
        "70:8B:CD" to "ASUS", "AC:9E:17" to "ASUS", "F0:2F:74" to "ASUS",
        // Ubiquiti
        "00:15:6D" to "Ubiquiti", "04:18:D6" to "Ubiquiti", "18:E8:29" to "Ubiquiti",
        "24:A4:3C" to "Ubiquiti", "44:D9:E7" to "Ubiquiti", "68:72:51" to "Ubiquiti",
        "74:83:C2" to "Ubiquiti", "78:8A:20" to "Ubiquiti", "80:2A:A8" to "Ubiquiti",
        "B4:FB:E4" to "Ubiquiti", "DC:9F:DB" to "Ubiquiti", "F0:9F:C2" to "Ubiquiti",
        // Cisco / Linksys / Meraki
        "00:0C:29" to "VMware", "00:1B:54" to "Cisco", "00:25:9C" to "Cisco-Linksys",
        "20:AA:4B" to "Cisco-Linksys", "58:6D:8F" to "Cisco-Linksys", "68:7F:74" to "Cisco-Linksys",
        "C0:C1:C0" to "Cisco-Linksys", "0C:8D:DB" to "Cisco Meraki", "E0:55:3D" to "Cisco Meraki",
        // Apple
        "00:1C:B3" to "Apple", "18:E7:F4" to "Apple", "28:CF:E9" to "Apple",
        "3C:15:C2" to "Apple", "5C:F9:38" to "Apple", "70:DE:E2" to "Apple",
        "8C:85:90" to "Apple", "A4:83:E7" to "Apple", "BC:52:B7" to "Apple",
        "D0:03:4B" to "Apple", "F0:18:98" to "Apple", "F4:5C:89" to "Apple",
        // Google / Nest
        "18:B4:30" to "Google Nest", "3C:5A:B4" to "Google", "54:60:09" to "Google",
        "64:16:66" to "Google Nest", "94:EB:2C" to "Google", "A4:77:33" to "Google",
        "D8:6C:63" to "Google", "F4:F5:D8" to "Google",
        // Samsung
        "00:16:32" to "Samsung", "14:49:E0" to "Samsung", "34:23:BA" to "Samsung",
        "50:CC:F8" to "Samsung", "78:47:1D" to "Samsung", "94:35:0A" to "Samsung",
        "BC:20:A4" to "Samsung", "CC:07:AB" to "Samsung", "F0:25:B7" to "Samsung",
        // Amazon / eero
        "00:FC:8B" to "Amazon", "34:D2:70" to "Amazon", "44:65:0D" to "Amazon",
        "68:54:FD" to "Amazon", "74:C2:46" to "Amazon", "F0:27:2D" to "Amazon",
        "78:D2:94" to "eero", "80:69:1A" to "eero",
        // D-Link / MikroTik / Synology / Zyxel / Arris
        "00:1B:11" to "D-Link", "1C:7E:E5" to "D-Link", "B8:A3:86" to "D-Link",
        "00:0C:42" to "MikroTik", "4C:5E:0C" to "MikroTik", "64:D1:54" to "MikroTik",
        "D4:CA:6D" to "MikroTik", "00:11:32" to "Synology", "90:09:D0" to "Synology",
        "00:19:CB" to "Zyxel", "CC:5D:4E" to "Zyxel", "00:1D:CE" to "ARRIS",
        "20:3D:66" to "ARRIS", "D8:30:62" to "ARRIS",
        // Huawei / Xiaomi / OnePlus
        "00:E0:FC" to "Huawei", "24:09:95" to "Huawei", "48:46:FB" to "Huawei",
        "70:72:3C" to "Huawei", "AC:E2:15" to "Huawei", "0C:1D:AF" to "Xiaomi",
        "28:6C:07" to "Xiaomi", "64:09:80" to "Xiaomi", "7C:1D:D9" to "Xiaomi",
        "C0:EE:FB" to "OnePlus",
        // Intel / Realtek / Qualcomm / Broadcom / Espressif / Raspberry Pi
        "00:1B:21" to "Intel", "3C:A9:F4" to "Intel", "68:05:CA" to "Intel",
        "8C:8D:28" to "Intel", "00:E0:4C" to "Realtek", "52:54:00" to "QEMU/KVM",
        "24:0A:C4" to "Espressif", "30:AE:A4" to "Espressif", "A4:CF:12" to "Espressif",
        "B8:27:EB" to "Raspberry Pi", "DC:A6:32" to "Raspberry Pi", "E4:5F:01" to "Raspberry Pi",
        "D8:3A:DD" to "Raspberry Pi",
        // Aruba / Juniper / Fortinet / Sonos / Roku / HP / Dell / Sony
        "00:0B:86" to "Aruba Networks", "24:DE:C6" to "Aruba Networks",
        "00:09:0F" to "Fortinet", "90:6C:AC" to "Fortinet",
        "00:0E:58" to "Sonos", "5C:AA:FD" to "Sonos", "B8:E9:37" to "Sonos",
        "B8:3E:59" to "Roku", "D8:31:34" to "Roku",
        "3C:D9:2B" to "HP", "00:14:22" to "Dell", "00:1D:BA" to "Sony"
    )

    fun lookupVendor(macOrBssid: String?): String {
        if (macOrBssid.isNullOrBlank()) return "Unknown vendor"
        val cleaned = macOrBssid.uppercase().replace("-", ":").trim()
        val parts = cleaned.split(":")
        if (parts.size < 3) return "Unknown vendor"
        val prefix = "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}:${parts[2].padStart(2, '0')}"
        // Detect locally administered / randomized MAC address (second hex digit of first byte has bit 1 set: 2, 6, A, E)
        val firstByte = parts[0].toIntOrNull(16)
        val found = prefixMap[prefix]
        if (found != null) return found
        if (firstByte != null && (firstByte and 0x02) != 0) {
            return "Randomized / Private MAC"
        }
        return "Unknown vendor"
    }
}
