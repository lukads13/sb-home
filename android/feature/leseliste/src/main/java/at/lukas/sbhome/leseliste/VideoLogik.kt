package at.lukas.sbhome.leseliste

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToLong

/** Wo ein Video steht und wie lang es ist, in Sekunden. Dauer 0 = unbekannt. */
data class VideoStand(val sekunden: Double, val dauer: Double = 0.0) {
    val anteil: Float get() = if (dauer > 0) (sekunden / dauer).coerceIn(0.0, 1.0).toFloat() else 0f
}

/** Wie ein Video in der App läuft. */
sealed interface VideoQuelle {
    /** Eingebetteter YouTube-Player, Stelle über die IFrame-API. */
    data class YouTube(val id: String) : VideoQuelle

    /** Eingebetteter Vimeo-Player, Stelle über player.js. */
    data class Vimeo(val id: String) : VideoQuelle

    /** Die Originalseite in der App (etwa TED); die Stelle liest ein Skript aus dem <video> der Seite. */
    data object Seite : VideoQuelle

    /** Braucht die App der Seite (Instagram, TikTok): nur angefangen oder fertig. */
    data object Extern : VideoQuelle
}

object VideoLogik {
    /** Herkunft für den eingebetteten Player. YouTube verlangt eine Herkunft, sonst Fehler 153. */
    const val HERKUNFT = "https://at.lukas.sbhome"

    private val youTubeId = Regex("""^[A-Za-z0-9_-]{11}$""")

    fun quelle(url: String): VideoQuelle {
        val seite = LeseLogik.seiteAusUrl(url)
        val pfad = url.substringAfter("://").substringAfter('/', "").substringBefore('#')
        val ohneAbfrage = pfad.substringBefore('?')
        return when {
            seite == "youtu.be" -> ohneAbfrage.substringBefore('/').let { if (youTubeId.matches(it)) VideoQuelle.YouTube(it) else VideoQuelle.Seite }
            seite.endsWith("youtube.com") || seite.endsWith("youtube-nocookie.com") -> {
                val ausV = abfrage(url, "v")
                val ausPfad = Regex("""^(?:shorts|embed|live|v)/([^/?]+)""").find(ohneAbfrage)?.groupValues?.get(1)
                val id = listOfNotNull(ausV, ausPfad).firstOrNull { youTubeId.matches(it) }
                if (id != null) VideoQuelle.YouTube(id) else VideoQuelle.Seite
            }
            seite.endsWith("vimeo.com") -> {
                val id = Regex("""(?:^|/)(\d{5,})(?:/|$)""").find(ohneAbfrage)?.groupValues?.get(1)
                if (id != null) VideoQuelle.Vimeo(id) else VideoQuelle.Seite
            }
            seite.endsWith("instagram.com") || seite.endsWith("tiktok.com") -> VideoQuelle.Extern
            else -> VideoQuelle.Seite
        }
    }

    private fun abfrage(url: String, name: String): String? =
        url.substringAfter('?', "").substringBefore('#').split('&')
            .firstOrNull { it.substringBefore('=') == name }?.substringAfter('=', "")?.takeIf { it.isNotEmpty() }

    /** Startzeit aus der Adresse: t=90, t=90s, t=1m30s, t=1h2m3s oder start=90. */
    fun startAusUrl(url: String): Double? {
        val wert = abfrage(url, "t") ?: abfrage(url, "start") ?: url.substringAfter("#t=", "").takeIf { it.isNotEmpty() } ?: return null
        wert.toDoubleOrNull()?.let { return it }
        val m = Regex("""^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$""").matchEntire(wert) ?: return null
        val (h, min, s) = m.destructured
        if (h.isEmpty() && min.isEmpty() && s.isEmpty()) return null
        return (h.toIntOrNull() ?: 0) * 3600.0 + (min.toIntOrNull() ?: 0) * 60.0 + (s.toIntOrNull() ?: 0)
    }

    /** 4:05, 12:30 oder 1:02:03. */
    fun zeitText(sekunden: Double): String {
        val g = sekunden.coerceAtLeast(0.0).roundToLong()
        val h = g / 3600
        val m = (g % 3600) / 60
        val s = g % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** Für die Liste: „bei 4:30 von 12:00“, ohne bekannte Dauer nur „bei 4:30“. */
    fun standText(stand: VideoStand?): String? {
        if (stand == null || stand.sekunden < 5) return null
        return if (stand.dauer > 0) "bei ${zeitText(stand.sekunden)} von ${zeitText(stand.dauer)}" else "bei ${zeitText(stand.sekunden)}"
    }

    /** Ab wo der Player startet: gemerkte Stelle, sonst die Zeit aus der Adresse. Kurz vor Schluss wieder von vorn. */
    fun startBei(url: String, stand: VideoStand?): Double {
        val s = stand?.sekunden ?: startAusUrl(url) ?: 0.0
        return if (stand != null && stand.dauer > 0 && stand.dauer - s < 10) 0.0 else s
    }

    /**
     * Adresse für den Fernseher: YouTube mit Zeit, damit die YouTube-App an der Stelle startet
     * und von dort gecastet werden kann. Andere Videos bleiben, wie sie sind.
     */
    fun fernsehLink(url: String, sekunden: Double): String = when (val q = quelle(url)) {
        is VideoQuelle.YouTube -> "https://www.youtube.com/watch?v=${q.id}" + (if (sekunden >= 1) "&t=${sekunden.toLong()}s" else "")
        is VideoQuelle.Vimeo -> "https://vimeo.com/${q.id}" + (if (sekunden >= 1) "#t=${sekunden.toLong()}s" else "")
        else -> url
    }

    /** Eine Zeitmarke in einer Notiz: wo sie im Text steht und welche Sekunde sie meint. */
    data class Zeitmarke(val bereich: IntRange, val sekunden: Double)

    // 4:30, 12:34 oder 1:02:03, aber nicht als Teil einer längeren Zahlenfolge
    private val zeitMuster = Regex("""(?<![\d:])(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)(?![\d:])""")

    /** Findet getippte oder eingefügte Zeiten wie 12:34 in einem Text. */
    fun zeitmarken(text: String): List<Zeitmarke> = zeitMuster.findAll(text).map { m ->
        val h = m.groupValues[1].toIntOrNull() ?: 0
        val min = m.groupValues[2].toInt()
        val s = m.groupValues[3].toInt()
        Zeitmarke(m.range, h * 3600.0 + min * 60 + s)
    }.toList()

    /** „Stelle merken“: hängt die Zeit als neue Zeile an die Notiz an. */
    fun zeitAnhaengen(gedanke: String, sekunden: Double): String {
        val zeit = zeitText(sekunden) + " "
        return if (gedanke.isBlank()) zeit else gedanke.trimEnd() + "\n" + zeit
    }

    /** „Zeit einfügen“: setzt die Zeit an der Schreibmarke ein, mit Leerzeichen davor und danach. */
    fun zeitEinfuegen(text: String, position: Int, sekunden: Double): Pair<String, Int> {
        val p = position.coerceIn(0, text.length)
        val davor = if (p > 0 && !text[p - 1].isWhitespace()) " " else ""
        val danach = if (p < text.length && text[p].isWhitespace()) "" else " "
        val einsatz = davor + zeitText(sekunden) + danach
        return (text.substring(0, p) + einsatz + text.substring(p)) to (p + einsatz.length)
    }

    /** Für Markdown: Zeiten werden zu Links an die Stelle im Video (nur YouTube und Vimeo). */
    fun zeitenVerlinken(text: String, url: String): String {
        if (quelle(url) !is VideoQuelle.YouTube && quelle(url) !is VideoQuelle.Vimeo) return text
        var ergebnis = text
        zeitmarken(text).asReversed().forEach { z ->
            val zeit = text.substring(z.bereich)
            ergebnis = ergebnis.replaceRange(z.bereich, "[$zeit](${fernsehLink(url, z.sekunden.coerceAtLeast(1.0))})")
        }
        return ergebnis
    }

    /** Springt im Player zur Sekunde. */
    fun springenAufruf(sekunden: Double): String {
        val s = sekunden.coerceAtLeast(0.0)
        return "try{player.seekTo($s,true);player.playVideo()}catch(e){}try{p.setCurrentTime($s);p.play()}catch(e){}" +
            "try{var v=document.querySelector('video');v.currentTime=$s;v.play()}catch(e){}"
    }

    /** Antwort von [STAND_AUFRUF] lesen: "[sekunden, dauer]" als JSON-Text. */
    fun standLesen(antwort: String?): VideoStand? {
        if (antwort == null || antwort == "null") return null
        val text = runCatching { LeseLogik.json.decodeFromString<String>(antwort) }.getOrNull() ?: antwort
        val feld = runCatching { LeseLogik.json.parseToJsonElement(text) as JsonArray }.getOrNull() ?: return null
        val s = (feld.getOrNull(0) as? JsonPrimitive)?.doubleOrNull ?: return null
        val d = (feld.getOrNull(1) as? JsonPrimitive)?.doubleOrNull ?: 0.0
        if (s.isNaN()) return null
        return VideoStand(s, if (d.isNaN() || d.isInfinite()) 0.0 else d)
    }

    /** Fragt die Stelle ab (beim Zurückgehen). Liefert "[sekunden, dauer]" oder null. */
    const val STAND_AUFRUF = "(function(){try{return window.bibStand?window.bibStand():null}catch(e){return null}})()"

    private fun js(s: String) = LeseLogik.json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(s))

    /** Seite mit eingebettetem Player. Meldet die Stelle alle paar Sekunden und bei Pause an „Bibliothek.stand“. */
    fun playerHtml(q: VideoQuelle, start: Double): String {
        val s = start.coerceAtLeast(0.0).toLong()
        val kopf = """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;height:100%;background:#000}#p,iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style></head><body>"""
        val melden = """var letzt=null;
function melden(t,d){letzt=[t,d||0];try{Bibliothek.stand(t,d||0)}catch(e){}}
window.bibStand=function(){return letzt?JSON.stringify(letzt):null};"""
        return when (q) {
            is VideoQuelle.YouTube -> """$kopf<div id="p"></div><script>$melden
var player;
function jetzt(){try{melden(player.getCurrentTime(),player.getDuration())}catch(e){}}
function onYouTubeIframeAPIReady(){
 player=new YT.Player('p',{videoId:${js(q.id)},playerVars:{start:$s,playsinline:1,rel:0,origin:${js(HERKUNFT)}},
  events:{onStateChange:function(e){if(e.data==1||e.data==2||e.data==0)jetzt();if(e.data==0){try{Bibliothek.ende()}catch(x){}}}}});
 setInterval(function(){try{if(player.getPlayerState()==1)jetzt()}catch(e){}},3000);
}
window.bibStand=function(){try{return JSON.stringify([player.getCurrentTime(),player.getDuration()])}catch(e){return letzt?JSON.stringify(letzt):null}};
</script><script src="https://www.youtube.com/iframe_api"></script></body></html>"""
            is VideoQuelle.Vimeo -> """$kopf<iframe id="v" src="https://player.vimeo.com/video/${q.id}?playsinline=1#t=${s}s" allow="autoplay; fullscreen; picture-in-picture" allowfullscreen></iframe>
<script src="https://player.vimeo.com/api/player.js"></script><script>$melden
var p=new Vimeo.Player(document.getElementById('v')),zuletzt=0;
p.on('timeupdate',function(d){var n=Date.now();if(n-zuletzt>3000){zuletzt=n;melden(d.seconds,d.duration)}else{letzt=[d.seconds,d.duration||0]}});
p.on('pause',function(d){melden(d.seconds,d.duration)});
p.on('ended',function(d){melden(d.seconds,d.duration);try{Bibliothek.ende()}catch(e){}});
</script></body></html>"""
            else -> error("Nur YouTube und Vimeo werden eingebettet")
        }
    }

    /**
     * Skript für eine Originalseite in der App (etwa TED): sucht das erste <video>, springt einmal zur
     * gemerkten Stelle und meldet alle paar Sekunden, wo es steht. Videos in fremden iframes erreicht es nicht.
     */
    fun seitenSkript(start: Double): String = """(function(){if(window.bibStand)return;var start=${start.coerceAtLeast(0.0).toLong()},gesprungen=start<1,ende=false;
function v(){return document.querySelector('video')}
function d(x){return isFinite(x.duration)?x.duration:0}
window.bibStand=function(){var x=v();return x?JSON.stringify([x.currentTime,d(x)]):null};
setInterval(function(){var x=v();if(!x)return;
 if(!gesprungen&&x.readyState>0){try{x.currentTime=start}catch(e){}gesprungen=true}
 if(!x.paused)try{Bibliothek.stand(x.currentTime,d(x))}catch(e){}
 if(x.ended&&!ende){ende=true;try{Bibliothek.ende()}catch(e){}}
},3000);})();"""
}
