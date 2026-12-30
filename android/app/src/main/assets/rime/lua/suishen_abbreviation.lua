-- SPDX-License-Identifier: GPL-3.0-or-later
-- Exact public abbreviations from the two bundled Rime-Ice English lists
-- and a small hand-written set of file extensions, study and office terms.
-- No scans, frequency changes or personal reads on ordinary keystrokes.
local spellings = {}
for word in ([[
AAB AAC ABB ABC ABCD ABS ACG ACK ACM ADB ADC ADHD ADM ADSL AGI AHK AIDS AIGC AJAX AMD AMOLED
ANKER ANSI AOSP APC APFS API APK APNIC ARM ASAP ASCII ASEAN ASIC ASMR ASN ASR ASUS ATI ATK ATM
ATS ATV AUD AUR AURIX AUX AVI AVIF AWS BBA BBC BBQ BBS BCC BGM BIOS BMP BMW BOC BSD BTC BTW BYD
CBA CBD CCD CCTV CDC CDMA CDN CDPR CEF CEO CES CFA CFO CGI CIA CIO CISC CLI CMOS CMS CNAME CNET
CNN CNY COO CORBA COVID CPA CPI CPU CRM CRUD CSDN CSS CSV CTG CTO CUDA CVE CWE DELL DHCP DHL
DHTML DISM DIY DJI DLC DLL DMCA DNA DNG DNS DOC DOCX DOM DOS DPI DSL DSLR DVD DYOR ECG EFI EML
EMP EMS EOD EPUB EPYC ERP ETA ETF ETH EUR FAQ FBI FDA FHD FIAT FIFA FIFO FLAC FOMO FOSS FPGA FPS
FTIR FTP FYI GBA GBC GBP GCC GDP GDPR GED GFM GFW GIF GIPHY GIS GMT GNU GPA GPIB GPIO GPL GPS
GPT GPU GRE GTA GUI GUID HBO HDD HDL HDMI HDR HDTV HEIC HEIF HEVC HHD HHKB HIV HKD HMCL HONOR
HRM HTML HTTP HTTPS HUAWEI HUD IBM ICANN ICMP ICP ICPC ICQ ICT ICU IDC IDE IEEE IELTS IEPL IETF
IFTTT IGN IINA IKEA IMAP IMBA IME IMF INTEL IPC IPFS IPLC IPN IPO IPTV IQIYI IQOS IRS ISBN ISO
ISP ISSN JBL JDBC JDK JPEG JPG JRE JRPG JSON JSP JTAG JVM KFC KIA KIOXIA KOOK KPI KTV LAN LCD
LED LEGO LGBT LGBTQ LGPL LGTM LIFO LLDB LLM LLVM LMAO LOL LSP LTE LTS LTSC MAPPA MBA MBN MBP MBR
MCP MCU MFA MIDI MIPS MIT MIUI MKV MOV MPD MPLS MPV MRI MSDN MSI MSN MSVC MTV MVC MVP MVVM NAPA
NAS NASA NASCAR NASDAQ NATO NBA NBC NCAA NDM NFC NFT NGFF NGO NLP NPC NPU NTFS NVIDIA NYC NYSE
OCR OCSP ODT OECD OKR OKX OLED OMG OOP OPPO ORM OSS OTC OTP PAC PCDN PCI PCMCIA PCR PDF PHD PHP
PNG POS POSIX PPI PPT PPTX PSP PTAL PUA PUBG PVC PVE PVP QUIC RAG RAM RAW REDMI REST RFC RFID
RFT RGB RHEL RION RISC RMB RNA ROM RPC RPG RSS RSVP RTF SARS SAT SATA SDDM SDK SEGGER SEO SFC
SFTP SIM SMS SMTP SNMP SOCKS SOHO SONY SOP SOS SPA SQL SSD SSH SSID SSL SSO STEM SUV SVG SVN TBD
TCL TCP TED TIFF TIOBE TLS TNT TOC TODO TOEFL TOEIC TOML TOTP TPM TPU TSMC TSV TTS UDP UEFI UFO
UHD UID UML UNESCO UNICEF UNO UPS URI URL USA USB USD USDC USDS USDT USSR UTC UTF UUID VASP VCD
VCR VCS VGA VHDL VIP VLAN VLESS VPN VPS WAN WAV WEBP WFH WLAN WMV WPS WSL WTO WWDC WWI WWII
WWIII XHTML XLS XLSX XML XXL YAML ZEALER
]]):gmatch("%S+") do spellings[word:lower()] = word end
local wordSpot = require("suishen_word_spot")
local replies = require("suishen_replies")
local whole = require("suishen_whole_terms")
local mixedSpaces = require("suishen_mixed_spaces")
local M = {fini = mixedSpaces.fini}

function M.init(env)
    local schema = env.engine.schema
    env.chinese = schema.schema_id == "rime_ice" or schema.schema_id == "double_pinyin_flypy"
    env.size = schema.config:get_int("menu/page_size") or 7
end

local function match(seg, env)
    if not env.chinese or env.size < 5 or env.size > 9 then return end
    local ctx = env.engine.context
    local raw = ctx.input
    local word = spellings[raw]
    if not word or not seg or seg.start ~= 0 or seg._end ~= #raw
        or ctx.caret_pos ~= #raw or not seg:has_tag("abc")
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_mixed_exact") then return end
    return word
end

function M.tags_match(seg,env)
    return match(seg,env) ~= nil or mixedSpaces.match(seg,env) ~= nil or whole.match(seg,env) ~= nil or replies.match(seg,env) ~= nil or wordSpot.match(seg,env) ~= nil
        or whole.match(seg,env,true) ~= nil or whole.expanded(seg,env) ~= nil
end

local function protected(item)
    local real = item:get_genuine()
    return not real or item.type:match("^user") or real.type:match("^user")
        or item.type == "suishen_shortcut" or real.type == "suishen_shortcut"
        or item.type == "custom_phrase" or real.type == "custom_phrase"
end

function M.func(input, env)
    local word = match(env.engine.context.composition:back(), env)
    if not word then
        local terms = mixedSpaces.match(env.engine.context.composition:back(), env)
        if terms then return mixedSpaces.func(input, env, terms) end
        local matches = whole.match(env.engine.context.composition:back(), env)
        if matches then return whole.func(input, env, matches) end
        local line, expanded = replies.match(env.engine.context.composition:back(), env)
        -- Keep explicit phrases. A generated sentence may follow a complete English word.
        local exact = type(line) ~= "string" and wordSpot.match(env.engine.context.composition:back(),env)
        if line or exact then return replies.func(input, env, line, exact, expanded) end
        if whole.match(env.engine.context.composition:back(),env,true) then
            return whole.func(input,env,nil)
        end
        local choices = whole.expanded(env.engine.context.composition:back(), env)
        if choices then return whole.more(input, env, choices) end
        for item in input:iter() do yield(item) end
        return
    end
    local page, seen, inserted = {}, false, false
    local function flush()
        local n = #page
        if not seen and (n < env.size or not protected(page[n])) then
            -- On empty lists Space used to pass through the typed letters.
            -- Keep that action first. Uppercase always requires a deliberate pick.
            if n == 0 then
                page[1] = Candidate("suishen_literal", 0, #word, word:lower(), "")
                n = 1
            end
            local at = math.min(env.size,n + 1)
            -- Keep the original first choice and Space. Put API next to APIs.
            if n >= 2 and page[1].text == word .. "s" then
                local safe = true
                for i = 2,n do if protected(page[i]) then safe = false end end
                if safe then at = 2 end
            end
            table.insert(page, at, Candidate("suishen_abbreviation", 0, #word, word, ""))
            inserted = true
        end
        for _,item in ipairs(page) do yield(item) end
        page = nil
    end
    for item in input:iter() do
        if page then
            seen = seen or item.text == word
            page[#page+1] = item
            if #page == env.size then flush() end
        elseif not inserted or item.text ~= word or item.start ~= 0 or item._end ~= #word or protected(item) then
            yield(item)
        end
    end
    if page then flush() end
end

return M
