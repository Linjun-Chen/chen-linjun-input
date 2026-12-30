// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.File
import java.security.MessageDigest

/** Rebuild the original bytes from the packaged rows before running the
 * previous digest and ordering tests. Never load a second test dictionary. */
internal object ReviewedLexicon {
    private val pins = mapOf(
        "suishen_edits.lua" to ("3aa1984c49e5f7d89290439e6148df8e7901da7b7828f19ac5a7ee3124bb9ee9" to "96aec7b98a5b041ee45d1e3de1184eacab28fe2c9f531e9a6401ac956e47dd2e"),
        "suishen_english_supplement.lua" to ("e375d78e531c95420523d5f3394c5756727caac22e5fadeef3e73bceb00ac6b1" to "46bec44c6b170c71715accc7a8633f65ea198cee3b5665a55e28206696a9786b"),
        "suishen_scowl_a.lua" to ("33c5551a4b1ec27649b24f68b36547bb6a212161796e4099680148eda14c0d38" to "e247d22a85c4d31c5d05a3c53a0efeca49751ced7b58aa7f0c40e27a336971d1"),
        "suishen_scowl_b.lua" to ("2f66e14360448fe4442912dfddf4f268da15c856afab9d1fdb869ca05153c4e1" to "ba43bb86f8b4961e9d04b97e24eeeee3a27ab946c761cae5e9fa282f2db8f32e"),
        "suishen_scowl_c.lua" to ("811c081446e3f0d837dfdc430742a48c24122c52dd5ffcb38db810d865420763" to "217323c46dc27849881c123ceab9aa9a0926771470798b004616474b47dc9e28"),
        "suishen_scowl_d.lua" to ("20225606fbecbab6030506bba304ddd1e04c8188a257347dd1474529b976a04d" to "c04c430e7052bf068f4db6c210138375baf12966cd7d0388049340068563d16f"),
        "suishen_scowl_e.lua" to ("88e5d91f11f345d0a5f11542151fe1f4cee62bf988f515a392a722996b3e2279" to "b6d1ba4cf68478df3c2397bcf7aaa7646be3e650bb014cd24f5bcccfdf17e451"),
        "suishen_scowl_f.lua" to ("6e795a4789f6f8e450217cec992e4752c3f33d178ea15743bb1f924ace2bcffb" to "226b0c0b48a4e9f7c3ea51fa807bf52df0af145659ec8e9236ac8a0340d2cae7"),
        "suishen_scowl_g.lua" to ("753f0748d04775a6b4a381ff5348529b968de531398cde39d2d1ada31a3aa1ca" to "0a90a6c1e46765a140d11dc8b7f83fd57318e2505a3528edef3f99955ad5442b"),
        "suishen_scowl_h.lua" to ("18ca397bfa73ae2ae816d1c03389c758dbc6acf588646cd7e6e2027fb7ffc5d3" to "33c7c2e64605b231876b31eabe0b8222ee59eba47660fc37d5483df5945a21cd"),
        "suishen_scowl_i.lua" to ("4eecad97b69caad034001a4d94f1567a52b6928a0ccd88a82dea94a9960c2734" to "f47733120d591ae54febc9c54d156a58cc895a7af9774d3f716b5e3ba9f0db57"),
        "suishen_scowl_j.lua" to ("68cd205efcfbd723537dc826ad963c4470f0760ea5e4c2fc1c524d3c387be730" to "af4319651ee5933d03e0142483e35d84469f3f3d68d7dbd0609cdee94e2a22a6"),
        "suishen_scowl_k.lua" to ("cccfa3fb4c9c08b3ae3dc4160e6f26af2a7d9ba27a01ffcf8ec93510ff3bdf9c" to "30ebce38ec9777dc46faeea9bf5af7bb9c8bdac4e9d45179bb36ac66c9843572"),
        "suishen_scowl_l.lua" to ("de9a0c9c77c428b13d0f45e1e54a227217882b3cc7ecd87a483990d1f4acdfbd" to "f0b0e2e0188eada4e124c4976879c2074baebd2963390f9b9e634091408853aa"),
        "suishen_scowl_m.lua" to ("dc3abd896ef8a9fef5e5ae09ad32f51144bc45284b8a6615131c550e163377a2" to "bf19c0f435ecf14618026c4976a710f2e260ccd8004da5a9f47eee3fb572f869"),
        "suishen_scowl_n.lua" to ("bc89d465fcba6333036ee9aadc1eb97a784a69f32d8b51323451aa6cbd96ebe3" to "c37f118701e18263c32ae88cfb6a5779888dd8ad55c11e3299adb722b120eb46"),
        "suishen_scowl_o.lua" to ("95ab676b795d7cee9ddf197a95d3b49e6c6f09aca4d61f6d9fda23015dd0dd51" to "cb1ce7bbe3b6c763ebf8dcca8dbb1e02d186a5db77029cb48aaa25075c6b33cb"),
        "suishen_scowl_p.lua" to ("3131a60ebded999897e00994492b18fe48c1504a6f8b053160b849fb38466606" to "2c9562a267cc45256fee428fb79135f55c9aa2d42b0ac378717259aa67963ee6"),
        "suishen_scowl_q.lua" to ("2f27b2e3e0c799b586b351d9ec3addd5ff6b308e7eacfe85f4e7ffa5b1771d81" to "dfbc7d10b9d2367ab6b7d14b9cf855102097186d166b83790c7c5613c1a525ec"),
        "suishen_scowl_r.lua" to ("188e96447d1b98a79e1b2a1d23b56fe02079347cc86880015cfd165321c03539" to "9eea86320674824fa6b3cfa69b54df7d906b3366ee5180b0e666c400434fffb6"),
        "suishen_scowl_s.lua" to ("a0bc7db091078a1ba60d93e0720b977a65a940cd1296de684e547299d2a07a77" to "f7696daf209a30eb2781dcb385b082a5c38f212e3022bf8cffa85eda190969b0"),
        "suishen_scowl_t.lua" to ("4f50b4b3e13f8afb941db3bf155b5692b38a2ae432b55afb8553ff69af5aee00" to "b51eef6027e73d34b3ae58ea8d8b5f97a7a992a9900acfbbc179a36bc452e20b"),
        "suishen_scowl_u.lua" to ("832ca5a9eaf56a3e27d093ef4fb0889beab703babd167eb8c25893a615a38c03" to "482a4d79b4f648842909b208901b255b299ba412bd6e27d32685efd3cd9021fc"),
        "suishen_scowl_v.lua" to ("82b86a592f785fa149e9f0db43dfe82f9de374b2d10fd14459c8f54123dd82c2" to "cb812202ddd115db0d74737a7d15a26d8da8ac4959df569709e11753ec668797"),
        "suishen_scowl_w.lua" to ("76b39fa811c44acbd3eae0ed88091eeebfe3d489c330373a653cd6841fdfc964" to "3e0d60c4be5453377de94731d1a125c5651cf2af517812c94e6cee6ea744bb15"),
        "suishen_scowl_x.lua" to ("a0cd9596ddbbeb85398535b966540e8558d2e39211c17eb8e76cb34061804379" to "2c4c5464c8d38e70be3fc3ff0c76eda5c767c2b4353fef3c04f2672013518f58"),
        "suishen_scowl_y.lua" to ("e0464a5f03e37c3bba8b6edc202461df2f07a80b4e2d4a525ab3b4a0a01d65f5" to "6f18f4eb9dc49b053cadb2351f132e124b75b35f12e0cf9bc7b674b918c8319b"),
        "suishen_scowl_z.lua" to ("c1341b247c083dbf3f3acf61836f6dfc94cd6ab3b916e4aaa7c49d4eb379a224" to "94fcf92ef171a9297b847e32c63629980fc7bd886458d074c66978c6c22ab726"),
        "suishen_word_heads.lua" to ("427cd93bf6d458b30424361be876ab04b84295f9eff68061bf776991d98c94eb" to "3aca3728ba12cca4b95ddd4ea9b076dee82418a3a5ad628bfe7e6e888f858d72"),
    )

    private fun digest(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun read(file: File): String {
        val (packed, legacy) = pins.getValue(file.name)
        check(digest(file.resolveSibling("suishen_lexicon_rows.lua").readBytes()) == "2ecc23728858383a0ce23d56c82ce1b34ee633b8b720de188b948954b58a1932")
        val bytes = file.readBytes()
        check(digest(bytes) == packed)
        var data = bytes.toString(Charsets.UTF_8)
        val marker = "require(\"suishen_lexicon_rows\")."
        while (marker in data) {
            val offset = data.indexOf(marker)
            val kind = data.substring(offset + marker.length).substringBefore("({\n")
            val start = data.indexOf("({\n", offset) + 3
            val end = data.indexOf("\n})", start)
            val sep = if (kind == "set") '|' else ';'
            val entries = data.substring(start, end).lines().flatMap { line ->
                val row = line.split('"')
                check(row.size == 5 && row[3].first() == sep && row[3].last() == sep)
                row[3].drop(1).dropLast(1).split(sep).onEach { check(it.substringBefore('=').take(2) == row[1]) }
            }
            val prefix = data.substring(0, offset)
            val expanded = if (prefix.endsWith("local proper=")) {
                "{}\nfor k in ([=[\n" + entries.joinToString("\n") + "\n]=]):gmatch(\"[a-z]+\") do proper[k]=true end"
            } else entries.joinToString("\n", "{\n", "\n}") { entry ->
                val k = entry.substringBefore('=')
                val v = entry.substringAfter('=')
                val indent = if (kind == "set" && prefix.endsWith("return ")) "" else "    "
                val value = when (kind) {
                    "set" -> "true"
                    "values" -> "\"$v\""
                    "forms" -> v.removeSuffix("+").split(',').joinToString(",","{",
                        if (v.endsWith("+")) ",lower=true}" else "}") { "\"$it\"" }
                    else -> error("Unknown lexicon format")
                }
                "$indent[\"$k\"]=$value,"
            }
            data = prefix + expanded + data.substring(end + 3)
        }
        check(digest(data.toByteArray()) == legacy) { file.name }
        return data
    }
}
