package com.eclipse.launcher.core.library

import androidx.compose.ui.graphics.Color

/**
 * A gaming system ECLIPSE can organise. Names are plain text; ECLIPSE draws its own artwork
 * (colour + monogram) and never uses manufacturers' logos.
 *
 * [folders] are folder names commonly used for this system (matched case-insensitively);
 * [extensions] are file types that belong to it. A file is assigned by folder first, then by
 * a unique extension.
 */
data class GameSystem(
    val id: String,
    val name: String,
    val short: String,
    val maker: String,
    val year: Int,
    val color: Long,
    val extensions: Set<String>,
    val folders: Set<String>,
) {
    val tint: Color get() = Color(color)
}

object SystemCatalog {
    val all: List<GameSystem> = listOf(
        sys("nes", "NES", "NES", "Nintendo", 1985, 0xFFC94F4F, "nes,fds,unf,unif", "nes,famicom,fc,fds"),
        sys("snes", "Super NES", "SNES", "Nintendo", 1991, 0xFF7B6FD6, "sfc,smc,swc,fig,bs", "snes,sfc,superfamicom,super nintendo"),
        sys("n64", "Nintendo 64", "N64", "Nintendo", 1996, 0xFF3FA06B, "n64,z64,v64,ndd", "n64,nintendo64"),
        sys("gc", "GameCube", "GC", "Nintendo", 2001, 0xFF6C5CE7, "gcm,gcz,rvz", "gc,gamecube,ngc"),
        sys("wii", "Wii", "WII", "Nintendo", 2006, 0xFF9FB8D0, "wbfs,wad", "wii"),
        sys("gb", "Game Boy", "GB", "Nintendo", 1989, 0xFF8FA36B, "gb", "gb,gameboy"),
        sys("gbc", "Game Boy Color", "GBC", "Nintendo", 1998, 0xFF5BC0A8, "gbc", "gbc,gameboycolor"),
        sys("gba", "Game Boy Advance", "GBA", "Nintendo", 2001, 0xFF7E6BE0, "gba", "gba,gameboyadvance"),
        sys("nds", "Nintendo DS", "NDS", "Nintendo", 2004, 0xFFB0B7C6, "nds,dsi", "nds,ds"),
        sys("3ds", "Nintendo 3DS", "3DS", "Nintendo", 2011, 0xFF4FB3D9, "3ds,cia,cci,cxi,3dsx", "3ds,n3ds"),
        sys("switch", "Nintendo Switch", "NSW", "Nintendo", 2017, 0xFF5AA9E6, "nsp,xci", "switch,nsw"),
        sys("psx", "PlayStation", "PS1", "Sony", 1994, 0xFF8E9AAF, "cue,chd,pbp,m3u,ccd,ecm", "psx,ps1,playstation"),
        sys("ps2", "PlayStation 2", "PS2", "Sony", 2000, 0xFF4F6BD9, "", "ps2,playstation2"),
        sys("psp", "PlayStation Portable", "PSP", "Sony", 2004, 0xFF6D7A99, "cso,pbp", "psp"),
        sys("psvita", "PlayStation Vita", "VITA", "Sony", 2011, 0xFF4A90C2, "vpk", "psvita,vita"),
        sys("genesis", "Genesis / Mega Drive", "MD", "Sega", 1988, 0xFF4C5FD5, "md,gen,smd", "genesis,megadrive,md"),
        sys("sms", "Master System", "SMS", "Sega", 1986, 0xFF4C88D5, "sms", "sms,mastersystem"),
        sys("gg", "Game Gear", "GG", "Sega", 1990, 0xFF6BB0A0, "gg", "gg,gamegear"),
        sys("segacd", "Sega CD", "SCD", "Sega", 1991, 0xFF5D6DB8, "", "segacd,megacd"),
        sys("32x", "Sega 32X", "32X", "Sega", 1994, 0xFFB86B6B, "32x", "32x,sega32x"),
        sys("saturn", "Saturn", "SAT", "Sega", 1994, 0xFF8A8FA8, "", "saturn,segasaturn"),
        sys("dreamcast", "Dreamcast", "DC", "Sega", 1998, 0xFFE07B39, "gdi,cdi", "dreamcast,dc"),
        sys("arcade", "Arcade", "ARC", "Various", 1978, 0xFFE0B341, "", "arcade,mame,fbneo,fba,cps1,cps2,cps3,neogeo"),
        sys("pce", "PC Engine / TurboGrafx", "PCE", "NEC", 1987, 0xFFD06BA8, "pce,sgx", "pce,pcengine,tg16,turbografx"),
        sys("atari2600", "Atari 2600", "2600", "Atari", 1977, 0xFFC98B4F, "a26", "atari2600,2600"),
        sys("lynx", "Atari Lynx", "LYNX", "Atari", 1989, 0xFFB58A5A, "lnx", "lynx,atarilynx"),
        sys("ngp", "Neo Geo Pocket", "NGP", "SNK", 1998, 0xFF5F8FB8, "ngp,ngc", "ngp,ngpc,neogeopocket"),
        sys("ws", "WonderSwan", "WS", "Bandai", 1999, 0xFF8FB85F, "ws,wsc", "ws,wsc,wonderswan"),
        sys("dos", "DOS", "DOS", "PC", 1981, 0xFF7A8A99, "", "dos,pc"),
        sys("ports", "Ports & Homebrew", "PRT", "Various", 2000, 0xFF9A8AE0, "", "ports,homebrew"),
    )

    private val byId = all.associateBy { it.id }
    private val byFolder: Map<String, GameSystem> = buildMap {
        for (s in all) for (f in s.folders) put(norm(f), s)
    }
    private val byExtension: Map<String, GameSystem> = buildMap {
        // only extensions that belong to exactly one system
        val counts = all.flatMap { it.extensions }.groupingBy { it }.eachCount()
        for (s in all) for (e in s.extensions) if (counts[e] == 1) put(e, s)
    }

    /** Disc/archive formats shared by many systems: they need a system folder to be identified. */
    val sharedExtensions = setOf("iso", "bin", "img", "zip", "7z", "chd", "cue", "m3u", "pbp", "elf")

    fun byId(id: String): GameSystem? = byId[id]

    fun forFolder(name: String): GameSystem? = byFolder[norm(name)]

    fun forExtension(ext: String): GameSystem? = byExtension[ext.lowercase()]

    fun isGameFile(ext: String): Boolean = ext.lowercase().let { it in sharedExtensions || byExtension.containsKey(it) || all.any { s -> it in s.extensions } }

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun sys(id: String, name: String, short: String, maker: String, year: Int, color: Long, ext: String, folders: String) =
        GameSystem(id, name, short, maker, year, color,
            ext.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            folders.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet() + id)
}
