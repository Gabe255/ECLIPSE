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
    // Extensions curated from ES-DE's Android system list (MIT): only real game formats, no emulator data files.
    val all: List<GameSystem> = listOf(
        sys("nes", "NES", "NES", "Nintendo", 1985, 0xFFC94F4F, "nes,fds,unf,unif,zip,7z", "nes,famicom,fc,fds"),
        sys("snes", "Super NES", "SNES", "Nintendo", 1991, 0xFF7B6FD6, "sfc,smc,swc,fig,bs,bsx,st,zip,7z", "snes,sfc,superfamicom,supernintendo"),
        sys("n64", "Nintendo 64", "N64", "Nintendo", 1996, 0xFF3FA06B, "n64,z64,v64,ndd,zip,7z", "n64,nintendo64"),
        sys("gc", "GameCube", "GC", "Nintendo", 2001, 0xFF6C5CE7, "iso,gcm,gcz,rvz,ciso,wia,m3u", "gc,gamecube,ngc"),
        sys("wii", "Wii", "WII", "Nintendo", 2006, 0xFF9FB8D0, "iso,wbfs,rvz,gcz,ciso,wia,wad", "wii"),
        sys("wiiu", "Wii U", "WIIU", "Nintendo", 2012, 0xFF3BA0C8, "wua,wud,wux,wuhb,rpx", "wiiu"),
        sys("gb", "Game Boy", "GB", "Nintendo", 1989, 0xFF8FA36B, "gb,dmg,sgb,zip,7z", "gb,gameboy"),
        sys("gbc", "Game Boy Color", "GBC", "Nintendo", 1998, 0xFF5BC0A8, "gbc,cgb,zip,7z", "gbc,gameboycolor"),
        sys("gba", "Game Boy Advance", "GBA", "Nintendo", 2001, 0xFF7E6BE0, "gba,agb,zip,7z", "gba,gameboyadvance"),
        sys("nds", "Nintendo DS", "NDS", "Nintendo", 2004, 0xFFB0B7C6, "nds,dsi,ids,zip,7z", "nds,ds"),
        sys("3ds", "Nintendo 3DS", "3DS", "Nintendo", 2011, 0xFF4FB3D9, "3ds,cia,cci,cxi,3dsx,z3dsx,zcci,zcxi", "3ds,n3ds"),
        sys("switch", "Nintendo Switch", "Switch", "Nintendo", 2017, 0xFF5AA9E6, "nsp,xci,nsz,xcz", "switch,nsw"),
        sys("psx", "PlayStation", "PS1", "Sony", 1994, 0xFF8E9AAF, "cue,chd,pbp,m3u,ccd,ecm,iso,bin,img,mdf", "psx,ps1,playstation"),
        sys("ps2", "PlayStation 2", "PS2", "Sony", 2000, 0xFF4F6BD9, "iso,chd,cso,ciso,gz,bin,img,mdf,nrg,isz,m3u", "ps2,playstation2"),
        sys("ps3", "PlayStation 3", "PS3", "Sony", 2006, 0xFF3D4E8C, "iso", "ps3,playstation3"),
        sys("psp", "PlayStation Portable", "PSP", "Sony", 2004, 0xFF6D7A99, "iso,cso,pbp,chd", "psp"),
        sys("psvita", "PlayStation Vita", "VITA", "Sony", 2011, 0xFF4A90C2, "vpk,mai,psvimg,zip", "psvita,vita,psv,vita3k,playstationvita,sonyvita"),
        sys("xbox", "Xbox", "XBOX", "Microsoft", 2001, 0xFF5E9E4A, "iso,xiso", "xbox"),
        sys("xbox360", "Xbox 360", "X360", "Microsoft", 2005, 0xFF7AB648, "iso,xex,zar", "xbox360,x360"),
        sys("genesis", "Genesis / Mega Drive", "MD", "Sega", 1988, 0xFF4C5FD5, "md,gen,smd,bin,zip,7z", "genesis,megadrive,md"),
        sys("sms", "Master System", "SMS", "Sega", 1986, 0xFF4C88D5, "sms,zip,7z", "sms,mastersystem"),
        sys("gg", "Game Gear", "GG", "Sega", 1990, 0xFF6BB0A0, "gg,zip,7z", "gg,gamegear"),
        sys("segacd", "Sega CD", "SCD", "Sega", 1991, 0xFF5D6DB8, "cue,chd,iso,m3u,bin", "segacd,megacd"),
        sys("32x", "Sega 32X", "32X", "Sega", 1994, 0xFFB86B6B, "32x,zip,7z", "32x,sega32x"),
        sys("saturn", "Saturn", "SAT", "Sega", 1994, 0xFF8A8FA8, "cue,chd,iso,m3u,ccd,mds,bin", "saturn,segasaturn"),
        sys("dreamcast", "Dreamcast", "DC", "Sega", 1998, 0xFFE07B39, "gdi,cdi,chd,cue,m3u,iso", "dreamcast,dc"),
        sys("arcade", "Arcade", "ARC", "Various", 1978, 0xFFE0B341, "zip,7z,neo", "arcade,mame,fbneo,fba,cps1,cps2,cps3"),
        sys("pce", "PC Engine / TurboGrafx", "PCE", "NEC", 1987, 0xFFD06BA8, "pce,sgx,cue,chd,zip,7z", "pce,pcengine,tg16,turbografx"),
        sys("atari2600", "Atari 2600", "2600", "Atari", 1977, 0xFFC98B4F, "a26,bin,zip,7z", "atari2600,2600"),
        sys("lynx", "Atari Lynx", "LYNX", "Atari", 1989, 0xFFB58A5A, "lnx,lyx,zip,7z", "lynx,atarilynx"),
        sys("ngp", "Neo Geo Pocket", "NGP", "SNK", 1998, 0xFF5F8FB8, "ngp,ngc,ngpc,zip,7z", "ngp,ngpc,neogeopocket"),
        sys("ws", "WonderSwan", "WS", "Bandai", 1999, 0xFF8FB85F, "ws,wsc,pc2,zip,7z", "ws,wsc,wonderswan"),
        sys("amiga", "Amiga", "AMIGA", "Commodore", 1985, 0xFFB5492F, "adf,adz,ccd,chd,cue,dms,fdi,hdf,hdz,ipf,iso,lha,m3u,mds,nrg,rp9,uae,7z,zip", "amiga,amiga500,amiga1200,amiga600,amigacd32,cd32"),
        sys("c64", "Commodore 64", "C64", "Commodore", 1982, 0xFF8A7F5A, "bin,cmd,crt,d2m,d4m,d64,d6z,d71,d7z,d80,d81,d82,d8z,g41,g4z,g64,g6z,gz,lnx,m3u,nbz,nib,p00,prg,t64,tap,vfl,vsf,x64,x6z,7z,zip", "c64,commodore64"),
        sys("3do", "3DO", "3DO", "Panasonic", 1993, 0xFFC9A227, "bin,chd,cue,iso,7z,zip", "3do,panasonic3do"),
        sys("virtualboy", "Virtual Boy", "VB", "Nintendo", 1995, 0xFFC2272D, "bin,vb,vboy,7z,zip", "virtualboy,vb"),
        sys("pokemini", "Pokémon Mini", "PM", "Nintendo", 2001, 0xFFF2C230, "min,7z,zip", "pokemini,pokemonmini"),
        sys("gameandwatch", "Game & Watch", "G&W", "Nintendo", 1980, 0xFFB0763A, "mgw,7z,zip", "gameandwatch,gw,lcdgames"),
        sys("neogeo", "Neo Geo", "NEOGEO", "SNK", 1990, 0xFFD4AF37, "neo,7z,zip", "neogeo,aes,mvs"),
        sys("neogeocd", "Neo Geo CD", "NGCD", "SNK", 1994, 0xFF9C8A3C, "chd,cue", "neogeocd,ngcd"),
        sys("sg1000", "SG-1000", "SG1000", "Sega", 1983, 0xFF4C6FB5, "68k,bin,bms,chd,cue,gen,gg,iso,m3u,md,mdx,ri,rom,sg,sgd,smd,sms,7z,zip", "sg1000,sg-1000"),
        sys("atari5200", "Atari 5200", "5200", "Atari", 1982, 0xFF7A6A5A, "a52,atr,atx,bin,car,cas,cdm,com,rom,xex,xfd,7z,zip", "atari5200,5200"),
        sys("atari7800", "Atari 7800", "7800", "Atari", 1986, 0xFF8C5A3C, "a78,bin,7z,zip", "atari7800,7800"),
        sys("jaguar", "Atari Jaguar", "JAG", "Atari", 1993, 0xFFB8323A, "abs,bin,cdi,cof,cue,j64,jag,prg,rom,7z,zip", "jaguar,atarijaguar"),
        sys("atarist", "Atari ST", "ST", "Atari", 1985, 0xFF6F7A85, "st,msa,stx,dim,ipf,m3u,7z,zip", "atarist"),
        sys("colecovision", "ColecoVision", "COLECO", "Coleco", 1982, 0xFF5A5A66, "bin,cas,col,cv,dsk,m3u,mx1,mx2,myv,ri,rom,sc,sg,7z,zip", "colecovision,coleco"),
        sys("intellivision", "Intellivision", "INTV", "Mattel", 1979, 0xFF8A6B3F, "bin,int,rom,7z,zip", "intellivision,intv"),
        sys("vectrex", "Vectrex", "VECTREX", "GCE", 1982, 0xFF3A3F55, "bin,gam,vc,vec,7z,zip", "vectrex"),
        sys("msx", "MSX", "MSX", "ASCII / Microsoft", 1983, 0xFF3F6FA8, "cas,col,di1,di2,dmk,dsk,fd1,fd2,m3u,mx1,mx2,ogv,ri,rom,sc,sg,wav,xsa,7z,zip", "msx,msx1,msx2,msxturbor"),
        sys("zxspectrum", "ZX Spectrum", "ZX", "Sinclair", 1982, 0xFF33363D, "dsk,gz,img,mgt,rzx,scl,sh,sna,szx,tap,trd,tzx,udi,z80,7z,zip", "zxspectrum,zx,spectrum"),
        sys("scummvm", "ScummVM", "SCUMM", "Adventure games", 1987, 0xFF4F9E3A, "scummvm,svm", "scummvm,scumm"),
        sys("ps4", "PlayStation 4", "PS4", "Sony", 2013, 0xFF2E4C9E, "ps4", "ps4,playstation4"),
        sys("ports", "Ports", "PORTS", "Various", 1990, 0xFFE0A030, "port", "ports"),
        sys("windows", "Windows PC", "PC", "Microsoft", 1995, 0xFF2D7DD2, "desktop,steam,epic,gog,amazon,pcgame", "windows,win,pcwindows,winlator,gamehub"),
        sys("steam", "Steam", "STEAM", "Valve", 2003, 0xFF1B2838, "steam,desktop,pcgame", "steam,gamenative"),
        sys("dos", "DOS", "DOS", "PC", 1981, 0xFF7A8A99, "dosz,zip", "dos,pc"),
        sys("remote", "Remote Play", "STREAM", "PS5 · Xbox · PC", 2020, 0xFF3B4A6B, "", ""),
        sys("android", "Android", "APP", "Google", 2008, 0xFF5BB974, "", ""),
    )

    /** Folders that hold emulator data, saves or artwork rather than games. Never scanned. */
    val skipFolders = setOf(
        "android", "nand", "sdmc", "cache", "shadercache", "shaders", "shader", "pipelinecache", "saves", "save", "savestates", "states",
        "screenshots", "screenshot", "bios", "firmware", "keys", "textures", "load", "dump", "logs", "log", "config", "configs", "cheats",
        "memcards", "memorycards", "media", "images", "covers", "boxart", "manuals", "videos", "snaps", "titles", "downloaded_media",
        "registered", "contents", "user", "sysdata", "amiibo", "dlc", "updates", "update", "patches", "mods", "crashdumps", "gamedata",
        "dev_hdd0", "dev_flash", "dev_usb000", "mlc01", "slc", "usr", "sys", "temp", "tmp", "lost.dir", "dcim", "music", "movies",
        "pictures", "ringtones", "notifications", "alarms", "podcasts", "documents", "recordings",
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

    /** Formats used by more than one system: they need a system folder to be identified. */
    val sharedExtensions: Set<String> = all.flatMap { it.extensions }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

    fun byId(id: String): GameSystem? = byId[id]

    fun forFolder(name: String): GameSystem? = byFolder[norm(name)]

    fun forExtension(ext: String): GameSystem? = byExtension[ext.lowercase()]

    fun isGameFile(ext: String): Boolean = ext.lowercase().let { e -> all.any { e in it.extensions } }

    /** True when [ext] is a game format for [system] (used when a file sits inside that system's folder). */
    fun accepts(system: GameSystem, ext: String): Boolean = ext.lowercase() in system.extensions

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun sys(id: String, name: String, short: String, maker: String, year: Int, color: Long, ext: String, folders: String) =
        GameSystem(id, name, short, maker, year, color,
            ext.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            folders.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet() + if (ext.isEmpty()) emptySet() else setOf(id))
}
