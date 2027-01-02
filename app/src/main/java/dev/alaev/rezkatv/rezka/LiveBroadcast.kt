package dev.alaev.rezkatv.rezka

data class LiveBroadcast(val csrf: String, val session: LiveSession, val programs: List<LiveProgram>)
