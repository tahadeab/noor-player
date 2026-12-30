package com.tahadeab.noorplayer.data.cast

/** A UPnP/DLNA device discovered on the local network. */
data class UpnpDevice(
    val name: String,
    val udn: String,
    val location: String,
    val deviceType: String,
    val contentDirectoryControlUrl: String? = null,
    val contentDirectoryServiceType: String? = null,
    val avTransportControlUrl: String? = null,
    val avTransportServiceType: String? = null
) {
    val isRenderer: Boolean get() = avTransportControlUrl != null || deviceType.contains("MediaRenderer", ignoreCase = true)
    val isServer: Boolean get() = contentDirectoryControlUrl != null || deviceType.contains("MediaServer", ignoreCase = true)
}

/** One entry returned by a DLNA ContentDirectory Browse call. */
data class DlnaEntry(
    val id: String,
    val title: String,
    val isContainer: Boolean,
    val url: String? = null,
    val mimeType: String? = null
)
