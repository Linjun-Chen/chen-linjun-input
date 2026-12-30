-- SPDX-License-Identifier: GPL-3.0-or-later
-- Public secondary dictionary, standalone English schema only.
local M = {}
-- Public case variants for standalone English. Set keys come only from
-- unmodified, packaged Rime Ice headwords whose spelling folds to the label.
-- SPDX-License-Identifier: GPL-3.0-or-later
-- Exact stand-alone English spellings. Generated from the pinned public
-- Rime Ice tables and the project glossary. This index stores no history.
local surfaceForms=require("suishen_lexicon_rows").forms({
    ["aa"] = ";aa=AA;aaliyah=Aaliyah;aaron=Aaron;aave=Aave;",
    ["ab"] = ";abba=Abba;abbott=Abbott;abby=Abby;abcd=ABCD+;abdul=Abdul;aberdeen=Aberdeen;abigail=Abigail;abraham=Abraham;abramoff=Abramoff;",
    ["ac"] = ";acapulco=Acapulco;access=Access+;acer=Acer;acrobat=Acrobat+;act=ACT+;activex=ActiveX;acura=Acura;acxiom=Acxiom;",
    ["ad"] = ";adam=Adam;adams=Adams;adaptec=Adaptec;addison=Addison;adelaide=Adelaide;adguard=AdGuard;adhd=ADHD;adios=Adios+;adler=Adler;adobe=Adobe+;adp=ADP;adrian=Adrian;adsense=AdSense+;adsl=ADSL;",
    ["ae"] = ";aeron=Aeron;aeropex=Aeropex;aesculapius=Aesculapius;aevo=Aevo;",
    ["af"] = ";afghan=Afghan+;afghanistan=Afghanistan;africa=Africa;african=African;afro=Afro;aftershokz=AfterShokz;",
    ["ag"] = ";agnes=Agnes;aguilera=Aguilera;",
    ["ah"] = ";ahmad=Ahmad;ahmed=Ahmed;",
    ["ai"] = ";ai=AI;aids=AIDS+;aigc=AIGC;airbnb=Airbnb;airdrop=AirDrop+;airplay=AirPlay+;airpods=AirPods;airtag=AirTag;",
    ["aj"] = ";ajax=AJAX;",
    ["ak"] = ";ak=AK;akon=Akon;akron=Akron;",
    ["al"] = ";alabama=Alabama;aladdin=Aladdin;alain=Alain;alan=Alan;alaska=Alaska;alaskan=Alaskan;alba=Alba;albania=Albania;albanian=Albanian;albany=Albany;albert=Albert;alberta=Alberta;alberto=Alberto;albion=Albion;albuquerque=Albuquerque;alec=Alec;alex=Alex;alexa=Alexa;alexander=Alexander;alexandra=Alexandra;alexandre=Alexandre;alexandria=Alexandria;alexis=Alexis;alfred=Alfred;algeria=Algeria;alibaba=Alibaba;alibris=Alibris;alicante=Alicante;alice=Alice;alicia=Alicia;alienware=Alienware;alipay=Alipay;alison=Alison;alita=Alita;alito=Alito;allah=Allah;allan=Allan;allegra=Allegra;allen=Allen;allison=Allison;alma=Alma;almalinux=AlmaLinux;alphafold=AlphaFold;alphago=AlphaGo;alps=Alps;alta=Alta;altavista=Altavista;altman=Altman;alton=Alton;alvin=Alvin;",
    ["am"] = ";amanda=Amanda;amarillo=Amarillo;amazon=Amazon+;ambien=Ambien;amdgpu=AMDgpu;amelia=Amelia;america=America;american=American;americana=Americana;americans=Americans;americas=Americas;ames=Ames;amex=Amex;amherst=Amherst;amiga=Amiga;amoled=AMOLED;amsterdam=Amsterdam;amytelecom=AmyTelecom;",
    ["an"] = ";anaconda=Anaconda+;anaheim=Anaheim;ancova=ANCOVA;anders=Anders;andersen=Andersen;anderson=Anderson;andorra=Andorra;andover=Andover;andre=Andre;andrea=Andrea;andreas=Andreas;andrew=Andrew;andrews=Andrews;android=Android+;andy=Andy;angela=Angela;angeles=Angeles;angelina=Angelina;angelo=Angelo;angie=Angie;anglican=Anglican;anglo=Anglo;angola=Angola;anguilla=Anguilla;angular=Angular+;angus=Angus;aniston=Aniston;anita=Anita;anna=Anna;annapolis=Annapolis;anne=Anne;annette=Annette;annie=Annie;anova=ANOVA;ansi=ANSI;ansible=Ansible;antarctic=Antarctic+;antarctica=Antarctica;anthony=Anthony;anthropic=Anthropic+;antigua=Antigua;antilles=Antilles;anton=Anton;antonio=Antonio;antony=Antony;anythingllm=AnythingLLM;",
    ["ao"] = ";aosp=AOSP;",
    ["ap"] = ";ap=AP;apaas=aPaaS;apache=Apache;apfs=APFS;aphrodite=Aphrodite;apis=APIs;apnic=APNIC;apollo=Apollo;appalachian=Appalachian;appcleaner=AppCleaner;appcode=AppCode;appflowy=AppFlowy;appimage=AppImage;appium=Appium;apple=Apple+;applecare=AppleCare;april=April;aptos=Aptos;",
    ["aq"] = ";aquarius=Aquarius;",
    ["ar"] = ";ar=AR;arab=Arab;arabia=Arabia;arabian=Arabian;arabic=Arabic;arabs=Arabs;arafat=Arafat;arbitrum=Arbitrum;arcadia=Arcadia;arcadian=Arcadian;arch=Arch+;arden=Arden;arduino=Arduino;ares=Ares;argentina=Argentina;argentine=Argentine;argos=Argos;argus=Argus;ariel=Ariel;aries=Aries;aristotle=Aristotle;arizona=Arizona;arkansas=Arkansas;arlington=Arlington;armani=Armani;armenia=Armenia;armenian=Armenian;armstrong=Armstrong;arnold=Arnold;arthas=Arthas;arthur=Arthur;aruba=Aruba;arweave=Arweave;arxiv=arXiv;",
    ["as"] = ";asap=ASAP;ascii=ASCII;asclepius=Asclepius;asean=ASEAN;ashanti=Ashanti;ashcroft=Ashcroft;asheville=Asheville;ashford=Ashford;ashland=Ashland;ashlee=Ashlee;ashley=Ashley;ashton=Ashton;asia=Asia;asian=Asian;asians=Asians;asic=ASIC;asics=Asics;asin=Asin;asmr=ASMR;asr=ASR;assemblyscript=AssemblyScript;assoc=Assoc+;aston=Aston;astoria=Astoria;astro=Astro;asus=ASUS;",
    ["at"] = ";atari=Atari;athena=Athena;athens=Athens;athlon=Athlon;ativan=Ativan;atkins=Atkins;atkinson=Atkinson;atlanta=Atlanta;atlantic=Atlantic;atlantis=Atlantis;atp=ATP;atreyu=Atreyu;",
    ["au"] = ";auc=AUC;auch=Auch;auckland=Auckland;audi=Audi;audiovox=Audiovox;audrey=Audrey;audubon=Audubon;august=August+;augusta=Augusta;augustine=Augustine;augustus=Augustus;aum=AUM;aurix=AURIX;aussie=Aussie;aust=Aust;austin=Austin;australasia=Australasia;australia=Australia;australian=Australian;australians=Australians;austria=Austria;austrian=Austrian;authenticator=Authenticator+;autocad=AutoCAD;autodesk=Autodesk;autohotkey=AutoHotkey;",
    ["av"] = ";av=AV;avalanche=Avalanche+;avalon=Avalon;avaya=Avaya;avery=Avery;avif=AVIF;avira=Avira;aviv=Aviv;avon=Avon;avril=Avril;",
    ["ax"] = ";axure=Axure;",
    ["az"] = ";azerbaijan=Azerbaijan;azure=Azure+;",
    ["ba"] = ";ba=BA;babylon=Babylon;bach=Bach;backblaze=Backblaze;baghdad=Baghdad;bahamas=Bahamas;bahrain=Bahrain;baidu=Baidu;baiduspider=Baiduspider;baja=Baja;baker=Baker+;bakersfield=Bakersfield;baldwin=Baldwin;bali=Bali;ballard=Ballard;baltic=Baltic;baltimore=Baltimore;bandizip=Bandizip;banff=Banff;bangalore=Bangalore;bangkok=Bangkok;bangladesh=Bangladesh;banning=Banning+;baptist=Baptist+;barbados=Barbados;barbara=Barbara;barbuda=Barbuda;barcelona=Barcelona;barnes=Barnes;barnett=Barnett;barrett=Barrett;barrie=Barrie;barron=Barron;barry=Barry;bartender=Bartender+;bartlett=Bartlett;barton=Barton;basel=Basel;bauer=Bauer;bayer=Bayer;bayes=Bayes;bayesian=Bayesian;baylor=Baylor;",
    ["bd"] = ";bdsm=BDSM;",
    ["be"] = ";beaumont=Beaumont;becker=Becker;bedford=Bedford;bedfordshire=Bedfordshire;beego=Beego;beethoven=Beethoven;beijing=Beijing;beirut=Beirut;belarus=Belarus;belfast=Belfast;belgian=Belgian;belgium=Belgium;belgrade=Belgrade;belize=Belize;belkin=Belkin;bell=Bell+;bella=Bella;bellsouth=Bellsouth;belmont=Belmont;bengal=Bengal;benin=Benin;benjamin=Benjamin;bennett=Bennett;benq=BenQ;benson=Benson;benton=Benton;benz=Benz;bergen=Bergen;berger=Berger;berkeley=Berkeley;berkshire=Berkshire;berlin=Berlin;bermuda=Bermuda;bern=Bern;bernadette=Bernadette;bernard=Bernard;bernardino=Bernardino;bernie=Bernie;bernstein=Bernstein;bert=Bert;bethany=Bethany;bethesda=Bethesda;bethlehem=Bethlehem;betsy=Betsy;betty=Betty;bev=BEV;beverly=Beverly;beyonce=Beyonce;",
    ["bh"] = ";bhutan=Bhutan;",
    ["bi"] = ";bibtex=BibTeX;biden=Biden;bild=Bild;bilder=Bilder;bilibili=Bilibili+;billie=Billie;biloxi=Biloxi;bim=BIM;binance=Binance;bing=Bing;bingbot=Bingbot;bios=BIOS;birmingham=Birmingham;bissau=Bissau;bitbucket=Bitbucket;bitcoin=Bitcoin+;bitcomet=BitComet;bitdefender=Bitdefender;bitfinex=Bitfinex;bitget=Bitget;bitmart=BitMart;bitpipe=Bitpipe;bitstamp=Bitstamp;bittensor=Bittensor;bitwarden=Bitwarden;",
    ["bl"] = ";blackburn=Blackburn;blackfriday=blackFriday;blackpool=Blackpool;blackwell=Blackwell;blair=Blair;blake=Blake;blanca=Blanca;blender=Blender+;blockchain=Blockchain+;bloglines=Bloglines;blogroll=Blogroll;bloomfield=Bloomfield;bloomington=Bloomington;bluetooth=Bluetooth;",
    ["bm"] = ";bmi=BMI;",
    ["bo"] = ";boeing=Boeing;boise=Boise;bolivia=Bolivia;bollywood=Bollywood;bolton=Bolton;bombay=Bombay;bonjour=Bonjour;bonn=Bonn;bono=Bono;boone=Boone;bootstrap=Bootstrap+;bordeaux=Bordeaux;boris=Boris;borland=Borland;bosch=Bosch;bose=Bose;bosnia=Bosnia;boston=Boston;botswana=Botswana;bournemouth=Bournemouth;bouvet=Bouvet;bowen=Bowen;bowie=Bowie;boyd=Boyd;boyle=Boyle;",
    ["bp"] = ";bpe=BPE;",
    ["br"] = ";braavos=Braavos;brackets=Brackets+;bradford=Bradford;bradley=Bradley;brady=Brady;braille=Braille+;brandon=Brandon;branson=Branson;braun=Braun;brazil=Brazil;brazilian=Brazilian;bremen=Bremen;brenda=Brenda;brendan=Brendan;brennan=Brennan;brentwood=Brentwood;brett=Brett;brian=Brian;bridgeport=Bridgeport;bridget=Bridget;bridgewater=Bridgewater;briggs=Briggs;brighton=Brighton;brisbane=Brisbane;bristol=Bristol;britain=Britain;british=British;britney=Britney;brittany=Brittany;broadcom=Broadcom;broadway=Broadway;brokeback=Brokeback;bronx=Bronx;brooke=Brooke;brooklyn=Brooklyn;brotato=Brotato;brown=Brown+;browne=Browne;bruce=Bruce;bruins=Bruins;brunei=Brunei;bruno=Bruno;brunswick=Brunswick;brussels=Brussels;bryan=Bryan;bryant=Bryant;bryce=Bryce;",
    ["bs"] = ";bsc=BSc;bscscan=BscScan;",
    ["bt"] = ";bt=BT;btitish=Btitish;btrfs=Btrfs;",
    ["bu"] = ";buchanan=Buchanan;buckingham=Buckingham;buckinghamshire=Buckinghamshire;buckley=Buckley;budapest=Budapest;buddha=Buddha;buddhism=Buddhism;buddhist=Buddhist;buhocleaner=BuhoCleaner;buick=Buick;bulgaria=Bulgaria;bulgarian=Bulgarian;bundlehunt=BundleHunt;burbank=Burbank;burberry=Burberry;burgundy=Burgundy+;burlington=Burlington;burma=Burma;burnett=Burnett;burt=Burt;burundi=Burundi;busch=Busch;",
    ["by"] = ";bybit=Bybit;byd=BYD;byrd=Byrd;byrne=Byrne;byron=Byron;bytedance=ByteDance;byword=Byword+;",
    ["ca"] = ";cabernet=Cabernet;cad=CAD+;cadillac=Cadillac;caesar=Caesar;caffeine=Caffeine+;cagr=CAGR;caicos=Caicos;cain=Cain;cairns=Cairns;cairo=Cairo;cajun=Cajun;calcbot=Calcbot;calcutta=Calcutta;caldwell=Caldwell;caledonia=Caledonia;calgary=Calgary;calhoun=Calhoun;calibre=Calibre;california=California;callaway=Callaway;callback=Callback+;callkit=CallKit;calvin=Calvin;cam=CAM+;camaro=Camaro;cambodia=Cambodia;cambridge=Cambridge;cambridgeshire=Cambridgeshire;camden=Camden;cameron=Cameron;cameroon=Cameroon;campbell=Campbell;canada=Canada;canadian=Canadian;canadians=Canadians;canberra=Canberra;cannes=Cannes;canon=Canon+;canterbury=Canterbury;canva=Canva;capcom=Capcom;capoo=Capoo;capri=Capri;capricorn=Capricorn;caps=Caps;capslock=CapsLock;captcha=CAPTCHA;cardano=Cardano;cardiff=Cardiff;carey=Carey;caribbean=Caribbean;carl=Carl;carleton=Carleton;carlife=CarLife;carlisle=Carlisle;carlo=Carlo;carlos=Carlos;carlsbad=Carlsbad;carlson=Carlson;carlton=Carlton;carmel=Carmel;carmen=Carmen;carnegie=Carnegie;carol=Carol+;carole=Carole;carolina=Carolina;caroline=Caroline;carolyn=Carolyn;carplay=CarPlay;carrera=Carrera;carrie=Carrie;carroll=Carroll;carson=Carson;carte=Carte;cartier=Cartier;cary=Cary;casey=Casey;casio=Casio;casper=Casper;cassidy=Cassidy;castro=Castro;catalan=Catalan;catherine=Catherine;catholic=Catholic+;catholics=Catholics;cathy=Cathy;caucasian=Caucasian;",
    ["cc"] = ";cctv=CCTV;",
    ["cd"] = ";cd=CD;cdf=CDF;cdma=CDMA;cdna=cDNA;cdpr=CDPR;",
    ["ce"] = ";cecil=Cecil;celebrex=Celebrex;celeron=Celeron;celexa=Celexa;celine=Celine;celsius=Celsius;celtic=Celtic;centos=CentOS;",
    ["cf"] = ";cfa=CFA;cfd=CFD;",
    ["cg"] = ";cgpa=CGPA;",
    ["ch"] = ";chainalysis=Chainalysis;chainlink=Chainlink;chandler=Chandler+;chanel=Chanel;chapman=Chapman;charles=Charles;charleston=Charleston;charlie=Charlie+;charlotte=Charlotte+;charlottesville=Charlottesville;charlton=Charlton;chatbox=ChatBox;chatgpt=ChatGPT;chatham=Chatham;chattanooga=Chattanooga;chavez=Chavez;chdbits=CHDBits;cheatsheet=CheatSheet;chelsea=Chelsea;cheltenham=Cheltenham;chembiodraw=ChemBioDraw;chen=Chen;cheney=Cheney;chennai=Chennai;cher=Cher;cherokee=Cherokee;cheryl=Cheryl;chesapeake=Chesapeake;cheshire=Cheshire;chester=Chester;chevelle=Chevelle;cheyenne=Cheyenne;chf=CHF;chiang=Chiang;chicago=Chicago;chico=Chico;chiikawa=Chiikawa;chilean=Chilean;china=China+;chinatown=Chinatown;chinese=Chinese;chloe=Chloe;chocolatey=Chocolatey;chris=Chris;christ=Christ;christchurch=Christchurch;christensen=Christensen;christi=Christi;christian=Christian+;christianity=Christianity;christians=Christians;christie=Christie;christina=Christina;christine=Christine;christmas=Christmas;christopher=Christopher;christy=Christy;chrome=Chrome+;chromebook=Chromebook;chromeos=ChromeOS;chrysler=Chrysler;churchill=Churchill;",
    ["ci"] = ";ci=CI;ciara=Ciara;cincinnati=Cincinnati;cinderella=Cinderella;cinity=Cinity;cisc=CISC;citrix=Citrix;citroen=Citroen;",
    ["cl"] = ";clair=Clair;clamav=ClamAV;clancy=Clancy;clang=Clang+;clapton=Clapton;clara=Clara;clare=Clare;claremont=Claremont;clarendon=Clarendon;clark=Clark;clarke=Clarke;clarkson=Clarkson;clashx=ClashX;claude=Claude;claudia=Claudia;claus=Claus;clawdbot=Clawdbot;clayton=Clayton;clemson=Clemson;cleveland=Cleveland;clickhouse=ClickHouse;clifford=Clifford;clifton=Clifton;clint=Clint;clinton=Clinton;clion=CLion;cliproxyapi=CLIProxyAPI;clive=Clive;clojure=Clojure;cloudapp=CloudApp;cloudflare=Cloudflare;cloudfront=CloudFront;cloudmagic=CloudMagic;cloudxns=CloudXNS;clyde=Clyde;",
    ["cm"] = ";cmake=CMake;cmo=CMO;cmos=CMOS;cmyk=CMYK;",
    ["cn"] = ";cn=CN;cname=CNAME;cnbeta=cnBeta;cnet=CNET;cny=CNY;",
    ["co"] = ";cobb=Cobb;cockroachdb=CockroachDB;coco=Coco;cocoapods=CocoaPods;cocos=Cocos;codebox=CodeBox;codebuddy=CodeBuddy;codeium=Codeium;codekit=CodeKit;codewhisperer=CodeWhisperer;codex=Codex+;codium=Codium;codiumai=CodiumAI;cody=Cody;coffeescript=CoffeeScript;cohen=Cohen;coinbase=Coinbase;coincheckup=CoinCheckup;coincodex=CoinCodex;coindesk=CoinDesk;coingecko=CoinGecko;coinglass=CoinGlass;coinmarketcap=CoinMarketCap;coinranking=Coinranking;colchester=Colchester;coldplay=Coldplay;coleman=Coleman;collins=Collins;colombia=Colombia;colombian=Colombian;colombo=Colombo;colorado=Colorado;coloros=ColorOS;columbia=Columbia;columbus=Columbus;comate=Comate;comcast=Comcast;comfyui=ComfyUI;commonmark=CommonMark;comodo=Comodo;comoros=Comoros;compound=Compound+;compton=Compton;computerworld=Computerworld;comstock=Comstock;conan=Conan;concordia=Concordia;conda=Conda;confucius=Confucius;congo=Congo;connecticut=Connecticut;connie=Connie;connor=Connor;conrad=Conrad;controlnet=ControlNet;conway=Conway;cooke=Cooke;copenhagen=Copenhagen;copilot=Copilot+;coppermine=Coppermine;corba=CORBA;corel=Corel;coreos=CoreOS;corey=Corey;corinthians=Corinthians;cornell=Cornell;cornerstone=Cornerstone+;cornwall=Cornwall;cortana=Cortana;cory=Cory;cosmos=Cosmos+;costco=Costco;costello=Costello;courtney=Courtney;coventry=Coventry;covid=COVID;covington=Covington;",
    ["cp"] = ";cp=CP;cpa=CPA;cpi=CPI;cpython=CPython;",
    ["cr"] = ";craig=Craig;craigslist=Craigslist;cramer=Cramer;crawford=Crawford;crdroid=crDroid;creole=Creole+;crete=Crete;crm=CRM;croatia=Croatia;croatian=Croatian;croix=Croix;crosby=Crosby;crossover=CrossOver+;croydon=Croydon;crud=CRUD;cruz=Cruz;cryptomator=Cryptomator;cryptoquant=CryptoQuant;",
    ["cs"] = ";cs=CS;csdn=CSDN;csv=CSV;",
    ["ct"] = ";ct=CT;ctrl=Ctrl;",
    ["cu"] = ";cuba=Cuba;cuban=Cuban;cuda=CUDA;cumberland=Cumberland;cumbria=Cumbria;cummings=Cummings;cunningham=Cunningham;curio=Curio+;curtis=Curtis;curve=Curve+;",
    ["cy"] = ";cygwin=Cygwin;cymru=Cymru;cynthia=Cynthia;cyprus=Cyprus;cyrus=Cyrus;",
    ["cz"] = ";czech=Czech;czechs=Czechs;",
    ["da"] = ";daewoo=Daewoo;dakota=Dakota;dallas=Dallas;dalton=Dalton;daly=Daly;damien=Damien;damon=Damon;dane=Dane;daniel=Daniel;danielle=Danielle;daniels=Daniels;danish=Danish+;danny=Danny;dansk=Dansk;dante=Dante;danville=Danville;dapp=DApp;dapps=DApps;darby=Darby;darcula=Darcula;darfur=Darfur;darlington=Darlington;darren=Darren;dart=Dart+;darth=Darth;dartmouth=Dartmouth;darwin=Darwin;databend=Databend;dataease=DataEase;datagraph=Datagraph;datagrip=DataGrip;datalore=Datalore;dataspell=DataSpell;dave=Dave;david=David;davidson=Davidson;davies=Davies;davis=Davis;dawson=Dawson;dayton=Dayton;daytona=Daytona;",
    ["db"] = ";dbeaver=DBeaver;dbmesh=DBMesh;",
    ["dc"] = ";dcf=DCF;",
    ["dd"] = ";ddos=DDoS;",
    ["de"] = ";deadpool=Deadpool;debbie=Debbie;debian=Debian;deborah=Deborah;debra=Debra;decatur=Decatur;december=December;deepl=DeepL;deepmind=DeepMind;deepseek=DeepSeek;deere=Deere;defillama=DefiLlama;delaware=Delaware;delhi=Delhi;dell=Dell+;della=Della;delphi=Delphi;delphic=Delphic;denis=Denis;denise=Denise;denmark=Denmark;dennis=Dennis;denny=Denny;denton=Denton;denver=Denver;depay=Depay;depeche=Depeche;dependabot=Dependabot;derbyshire=Derbyshire;deribit=Deribit;detroit=Detroit;deviantart=DeviantArt;devon=Devon;devonthink=DEVONthink;devops=DevOps;devsecops=DevSecOps;dewey=Dewey;",
    ["df"] = ";dft=DFT;",
    ["dh"] = ";dhcp=DHCP;dhtml=DHTML;",
    ["di"] = ";diablo=Diablo;diana=Diana;diane=Diane;dickinson=Dickinson;dickson=Dickson;diego=Diego;dify=Dify;diggs=Diggs;digimon=Digimon;digitalocean=DigitalOcean;dillon=Dillon;dimm=DIMM;dior=Dior;directus=Directus;directx=DirectX;discord=Discord;diskgenius=DiskGenius;dism=DISM;disney=Disney;disneyland=Disneyland;disqus=Disqus;diumoo=Diumoo;divx=DivX;dixie=Dixie;dixon=Dixon;",
    ["dj"] = ";dj=DJ;django=Django;dji=DJI;djibouti=Djibouti;djvu=DjVu;",
    ["dl"] = ";dlsite=DLsite;",
    ["dm"] = ";dmca=DMCA;",
    ["dn"] = ";dnn=DNN;dnsmasq=Dnsmasq;dnspod=DNSPod;",
    ["do"] = ";docbook=DocBook;docker=Docker+;dockerfile=Dockerfile;docusaurus=Docusaurus;doge=Doge+;dogecoin=Dogecoin;dolby=Dolby;dominic=Dominic;dominica=Dominica;dominican=Dominican;donald=Donald;doncaster=Doncaster;donna=Donna;donovan=Donovan;doppler=Doppler;dora=Dora;doris=Doris;dorothy=Dorothy;dorset=Dorset;dota=Dota;dotcover=dotCover;dotmemory=dotMemory;dotpeek=dotPeek;dottrace=dotTrace;doubao=Doubao;doug=Doug;douglas=Douglas;douyin=Douyin;dover=Dover;downie=Downie;doyle=Doyle;",
    ["dr"] = ";dracula=Dracula;dram=DRAM+;dreamcast=Dreamcast;dreamweaver=Dreamweaver;dresden=Dresden;dropbox=Dropbox;dropzone=Dropzone;drupal=Drupal;",
    ["ds"] = ";dsp=DSP;",
    ["du"] = ";duane=Duane;dubai=Dubai;dubbo=Dubbo;dublin=Dublin;duckdb=DuckDB;duckduckgo=DuckDuckGo;dudley=Dudley;duluth=Duluth;duncan=Duncan;dundee=Dundee;dunlop=Dunlop;dunn=Dunn;dupont=DuPont;durango=Durango;durban=Durban;durham=Durham;dustin=Dustin;dutch=Dutch+;",
    ["dv"] = ";dvds=DVDs;dvi=DVI;",
    ["dw"] = ";dwight=Dwight;",
    ["dy"] = ";dydx=dYdX;dylan=Dylan;dyor=DYOR;dyson=Dyson;",
    ["ea"] = ";earpods=EarPods;eason=Eason;easter=Easter;eastman=Eastman;easton=Easton;easyshare=EasyShare;eaton=Eaton;",
    ["eb"] = ";ebit=EBIT;ebitda=EBITDA;ebpf=eBPF;",
    ["ec"] = ";ecards=eCards;ecc=ECC;ecg=ECG;echarts=ECharts;ecmascript=ECMAScript;econpapers=EconPapers;ecuador=Ecuador;",
    ["ed"] = ";eddie=Eddie;eden=Eden;edge=Edge+;edinburgh=Edinburgh;edison=Edison;edith=Edith;edmonton=Edmonton;edmund=Edmund;edutools=EduTools;edward=Edward;edwards=Edwards;edwin=Edwin;",
    ["ee"] = ";eeg=EEG;",
    ["eg"] = ";egpu=eGPU;egypt=Egypt;egyptian=Egyptian;",
    ["ei"] = ";eileen=Eileen;einstein=Einstein;",
    ["el"] = ";elaine=Elaine;elasticsearch=Elasticsearch;eleanor=Eleanor;electra=Electra;electron=Electron+;elena=Elena;elgin=Elgin;elijah=Elijah;eliot=Eliot;elisabeth=Elisabeth;eliza=Eliza;elizabeth=Elizabeth;ellen=Ellen;elliot=Elliot;elliott=Elliott;ellis=Ellis;elon=Elon;elsevier=Elsevier;elton=Elton;",
    ["em"] = ";emacs=Emacs;emerson=Emerson;emily=Emily;eminem=Eminem;emma=Emma;emmanuel=Emmanuel;emory=Emory;",
    ["en"] = ";encarta=Encarta;endnote=Endnote;enfield=Enfield;engadget=Engadget;england=England;englewood=Englewood;english=English;enron=Enron;entropy=Entropy+;envoy=Envoy+;enya=Enya;",
    ["ep"] = ";eps=EPS;epstein=Epstein;epub=EPUB;epyc=EPYC;",
    ["er"] = ";eric=Eric;erickson=Erickson;ericsson=Ericsson;erie=Erie;erin=Erin;eritrea=Eritrea;erlang=Erlang;ernest=Ernest;ernst=Ernst;erp=ERP;",
    ["es"] = ";esa=ESA;esata=eSATA;escherichia=Escherichia;esg=ESG;esim=eSIM;eslint=ESLint;esperanto=Esperanto;essex=Essex;esther=Esther;estonia=Estonia;estonian=Estonian;",
    ["et"] = ";eta=ETA+;etd=ETD;etf=ETF;ethan=Ethan;ethena=Ethena;ethereum=Ethereum;ethernet=Ethernet;etherscan=Etherscan;ethiopia=Ethiopia;ethiopian=Ethiopian;",
    ["eu"] = ";eu=EU;eugene=Eugene;euler=Euler;eureka=Eureka+;europa=Europa;europe=Europe;european=European;europeans=Europeans;",
    ["ev"] = ";ev=EV;evan=Evan;evans=Evans;evansville=Evansville;evelyn=Evelyn;everest=Everest;everett=Everett;evernote=Evernote;everquest=EverQuest;",
    ["ex"] = ";excalibur=Excalibur;excalidraw=Excalidraw;excel=Excel+;exeter=Exeter;exfat=ExFAT;exif=EXIF,Exif;expasy=Expasy;express=Express+;",
    ["ez"] = ";ezekiel=Ezekiel;ezine=Ezine;ezra=Ezra;",
    ["fa"] = ";facebook=Facebook;facetime=FaceTime;factorio=Factorio;fahrenheit=Fahrenheit;fairmont=Fairmont;falkland=Falkland;fantastical=Fantastical+;faqs=FAQs;fargo=Fargo;farmington=Farmington;faroe=Faroe;farrell=Farrell;fastapi=FastAPI;fastgpt=FastGPT;fastify=Fastify;fastmail=Fastmail;fayette=Fayette;fayetteville=Fayetteville;",
    ["fc"] = ";fcitx=Fcitx;",
    ["fe"] = ";fea=FEA;february=February;fedex=FedEx;fedora=Fedora+;fehelper=FeHelper;feign=Feign+;feinberg=Feinberg;felix=Felix;fem=FEM;ferdinand=Ferdinand;ferguson=Ferguson;fernandez=Fernandez;fernando=Fernando;ferrari=Ferrari;ferris=Ferris;",
    ["ff"] = ";ffmpeg=FFmpeg;fft=FFT;",
    ["fi"] = ";fiat=FIAT;fiba=FIBA;fifa=FIFA;fifo=FIFO;figma=Figma;fiji=Fiji;filecoin=Filecoin;filemaker=FileMaker;fileplanet=FilePlanet;filevault=FileVault;filipino=Filipino;finepix=FinePix;finland=Finland;finn=Finn;finnish=Finnish;fiona=Fiona;firefox=Firefox;firstgov=FirstGov;fischer=Fischer;fitzgerald=Fitzgerald;",
    ["fl"] = ";flameshot=Flameshot;flask=Flask+;flatpak=Flatpak;fleming=Fleming;fletcher=Fletcher;flickr=Flickr+;flink=Flink;floorp=Floorp;florence=Florence;flores=Flores;florida=Florida;floyd=Floyd;flutter=Flutter+;flyme=Flyme;flynn=Flynn;",
    ["fn"] = ";fn=Fn;",
    ["fo"] = ";foley=Foley;fomo=FOMO;forbes=Forbes;ford=Ford+;forecast=Forecast+;forklift=ForkLift+;forrest=Forrest;forrester=Forrester;fortran=Fortran;foss=FOSS;fourier=Fourier;",
    ["fp"] = ";fpga=FPGA;",
    ["fr"] = ";france=France;frances=Frances;francesco=Francesco;francis=Francis;francisco=Francisco;franco=Franco;francois=Francois;frank=Frank+;frankenstein=Frankenstein;frankfurt=Frankfurt;frankie=Frankie;franklin=Franklin;franz=Franz;fraser=Fraser;fred=Fred;freddie=Freddie;frederic=Frederic;frederick=Frederick;freebsd=FreeBSD;freelists=FreeLists;fremont=Fremont;french=French+;frey=Frey;friday=Friday;fridays=Fridays;friedman=Friedman;friedrich=Friedrich;fritz=Fritz+;frundles=Frundles;",
    ["ft"] = ";ftir=FTIR;",
    ["fu"] = ";fuji=Fuji;fujifilm=FujiFilm,Fujifilm;fullerton=Fullerton;fulton=Fulton;futuna=Futuna;",
    ["fx"] = ";fx=FX;",
    ["fy"] = ";fyne=Fyne;",
    ["ga"] = ";gaap=GAAP;gabon=Gabon;gabriel=Gabriel;gaelic=Gaelic;gail=Gail;gainesville=Gainesville;galgame=GalGame;galileo=Galileo;gallagher=Gallagher;galloway=Galloway;galveston=Galveston;galway=Galway;gambia=Gambia;gameboy=GameBoy;gamecube=GameCube;gamefaqs=GameFAQs;gamefi=GameFi;gan=GAN+;gandhi=Gandhi;gannett=Gannett;garcia=Garcia;garde=Garde;gardner=Gardner;garena=Garena;garfield=Garfield;garrett=Garrett;gartner=Gartner;gary=Gary;gatsby=Gatsby;gatwick=Gatwick;gauteng=Gauteng;gavin=Gavin;gaza=Gaza;",
    ["gb"] = ";gboard=Gboard;",
    ["gc"] = ";gcse=GCSE;",
    ["gd"] = ";gdpr=GDPR;",
    ["ge"] = ";geekbench=Geekbench;geeknote=GeekNote;geely=Geely;geforce=GeForce;gemini=Gemini+;genbank=GenBank;geneva=Geneva;geoff=Geoff;geoffrey=Geoffrey;geoip=GeoIP;georg=Georg;george=George;georges=Georges;georgetown=Georgetown;georgia=Georgia;georgian=Georgian;gerald=Gerald;geralt=Geralt;gerard=Gerard;german=German;germans=Germans;germany=Germany;gerry=Gerry;gestimer=Gestimer;getty=Getty;",
    ["gh"] = ";ghana=Ghana;ghostnote=GhostNote;ghosttile=GhostTile;ghostty=Ghostty;",
    ["gi"] = ";gibbs=Gibbs;gibraltar=Gibraltar;gibson=Gibson;gifs=GIFs;gigadevice=GigaDevice;giles=Giles;gilmore=Gilmore;gina=Gina;giorgio=Giorgio;giovanni=Giovanni;giphy=GIPHY;git=Git+;gitbook=GitBook;gitbucket=GitBucket;gitbutler=GitButler;gitea=Gitea;gitee=Gitee;github=GitHub;gitlab=GitLab;",
    ["gl"] = ";glasgow=Glasgow;glassnode=Glassnode;glendale=Glendale;glenn=Glenn;gloria=Gloria;gloucester=Gloucester;gloucestershire=Gloucestershire;",
    ["gm"] = ";gmail=Gmail;gmat=GMAT;gmbh=GmbH;",
    ["gn"] = ";gnss=GNSS;",
    ["go"] = ";go=Go+;goagentx=GoagentX;godaddy=GoDaddy;godot=Godot;godsmack=Godsmack;goframe=GoFrame;gogs=Gogs;goland=GoLand;golang=Golang;goldberg=Goldberg;goldendict=GoldenDict;goldman=Goldman;goldmark=Goldmark;goldstein=Goldstein;gomez=Gomez;gonzales=Gonzales;gonzalez=Gonzalez;goodwin=Goodwin;google=Google+;googlebot=Googlebot;gopro=GoPro;gordon=Gordon;gothic=Gothic;gould=Gould;",
    ["gp"] = ";gpa=GPA;gpib=GPIB;gpio=GPIO;gpts=GPTs;",
    ["gr"] = ";gradle=Gradle+;grafana=Grafana;graffle=Graffle;grafton=Grafton;graham=Graham+;granada=Granada;grande=Grande;graphql=GraphQL;gravatar=Gravatar;gray=Gray+;gre=GRE;greece=Greece;greek=Greek;greeks=Greeks;greenberg=Greenberg;greene=Greene;greenland=Greenland;greensboro=Greensboro;greenville=Greenville;greenwich=Greenwich;gregg=Gregg;gregory=Gregory;grenada=Grenada;grenadines=Grenadines;greptimedb=GreptimeDB;griffith=Griffith;griffiths=Griffiths;grpc=gRPC;gru=GRU;",
    ["gu"] = ";guadeloupe=Guadeloupe;guam=Guam;guatemala=Guatemala;gucci=Gucci;guernsey=Guernsey;guiana=Guiana;guid=GUID;guinness=Guinness;gundam=Gundam;gupta=Gupta;gustav=Gustav;gutenberg=Gutenberg;guyana=Guyana;",
    ["gv"] = ";gvim=gVim;",
    ["gw"] = ";gwen=Gwen;",
    ["gy"] = ";gypsy=Gypsy+;",
    ["gz"] = ";gzip=Gzip;",
    ["ha"] = ";hackintosh=Hackintosh;hades=Hades;hadoop=Hadoop;hague=Hague;hahn=Hahn;haiti=Haiti;haitian=Haitian;halifax=Halifax;hallelujahim=hallelujahIM;halloween=Halloween;hamas=Hamas;hamilton=Hamilton;hammerspoon=Hammerspoon;hammond=Hammond;hampshire=Hampshire;hampton=Hampton;hancock=Hancock;handbrake=HandBrake+;handel=Handel;handoff=Handoff;handover=Handover+;hanlp=HanLP;hanna=Hanna;hannah=Hannah;hannover=Hannover;hanoi=Hanoi;hanover=Hanover;hans=Hans;hansard=Hansard;hanson=Hanson;harding=Harding;harington=Harington;harlem=Harlem;harman=Harman;harmony=Harmony+;harmonyos=HarmonyOS;harold=Harold;harriet=Harriet;harrington=Harrington;harris=Harris;harrisburg=Harrisburg;harrison=Harrison;harry=Harry+;hartford=Hartford;hartley=Hartley;harvard=Harvard;harvey=Harvey;hasbro=Hasbro;hashkey=HashKey;hashsum=Hashsum;haskell=Haskell;hasselblad=Hasselblad;hastings=Hastings;havana=Havana;hawaii=Hawaii;hawaiian=Hawaiian;hawkins=Hawkins;hawks=Hawks;hawthorne=Hawthorne;hayden=Hayden;hayes=Hayes;haynes=Haynes;hays=Hays;hazel=Hazel+;",
    ["hb"] = ";hbase=HBase;",
    ["hc"] = ";hci=HCI;",
    ["hd"] = ";hdmi=HDMI;hdr=HDR;hdtv=HDTV;",
    ["he"] = ";heather=Heather+;heathrow=Heathrow;hebrew=Hebrew;hebrews=Hebrews;heidelberg=Heidelberg;heidi=Heidi;heinz=Heinz;heisenberg=Heisenberg;helen=Helen;helena=Helena;helsinki=Helsinki;helvetica=Helvetica;henderson=Henderson;hendrix=Hendrix;henri=Henri;henry=Henry;heptabase=Heptabase;herbert=Herbert;hercules=Hercules;hereford=Hereford;herman=Herman;hernandez=Hernandez;hershey=Hershey;hertfordshire=Hertfordshire;herzegovina=Herzegovina;hess=Hess;hev=HEV;hevc=HEVC;hewitt=Hewitt;hexo=Hexo;",
    ["hh"] = ";hhkb=HHKB;",
    ["hi"] = ";hibernate=Hibernate+;hicar=HiCar;higgins=Higgins;hilary=Hilary;hilfiger=Hilfiger;hillary=Hillary;hilton=Hilton;hindi=Hindi;hindu=Hindu;hispanic=Hispanic;hitachi=Hitachi;hitchcock=Hitchcock;hitler=Hitler;hive=Hive+;",
    ["hk"] = ";hk=HK;hkd=HKD;",
    ["hm"] = ";hmcl=HMCL;",
    ["ho"] = ";hobart=Hobart;hobbs=Hobbs;hoffman=Hoffman;hokkaido=Hokkaido;holloway=Holloway;hollywood=Hollywood;holmes=Holmes;homebrew=Homebrew;homekit=HomeKit;homepod=HomePod;homeview=HomeView;honda=Honda+;honduras=Honduras;hono=Hono;honolulu=Honolulu;honor=HONOR+;hopkins=Hopkins;horton=Horton;hostus=HostUS;houghton=Houghton;houston=Houston;howard=Howard;howe=Howe;howell=Howell;",
    ["hr"] = ";hr=HR;",
    ["ht"] = ";html=HTML;http=HTTP;httpdns=HTTPDNS;https=HTTPS;",
    ["hu"] = ";huawei=Huawei;hubbard=Hubbard;hudson=Hudson;huffman=Huffman;huggingface=HuggingFace;hugh=Hugh;hughes=Hughes;hughie=Hughie;hugo=Hugo;humboldt=Humboldt;humphrey=Humphrey;hungarian=Hungarian;hungary=Hungary;huntington=Huntington;huntsville=Huntsville;huobi=Huobi;huron=Huron;hussein=Hussein;hutchinson=Hutchinson;",
    ["hy"] = ";hyde=Hyde;hyderabad=Hyderabad;hynix=Hynix;hyperliquid=Hyperliquid;hypertext=Hypertext+;hysteria=Hysteria+;hyundai=Hyundai+;",
    ["ia"] = ";iaas=IaaS;iata=IATA;",
    ["ib"] = ";ib=IB;iban=IBAN;ibiza=Ibiza;ibook=iBook;ibus=iBus;",
    ["ic"] = ";ic=IC;icann=ICANN;icao=ICAO;iceland=Iceland;icelander=Icelander;icelandic=Icelandic;icloud=iCloud;icmp=ICMP;icpc=ICPC;",
    ["id"] = ";id=ID;idaho=Idaho;ideavim=IdeaVim;identifier=Identifier+;",
    ["ie"] = ";ie=IE;iec=IEC;ieee=IEEE;ielts=IELTS;iepl=IEPL;ietf=IETF;iexplorer=iExplorer;",
    ["if"] = ";iffmpeg=iFFmpeg;ifrs=IFRS;ifttt=IFTTT;",
    ["ig"] = ";igalia=Igalia;igcse=IGCSE;",
    ["ii"] = ";iid=IID;iina=IINA;",
    ["ik"] = ";iklear=iKlear;",
    ["il"] = ";illinois=Illinois;illustrator=Illustrator+;",
    ["im"] = ";imac=iMac;imap=IMAP;imazing=iMazing;imba=IMBA;imdb=IMDb;imessage=iMessage;imore=iMore;imtoken=imToken;",
    ["in"] = ";inboard=Inboard+;india=India;indian=Indian;indiana=Indiana;indianapolis=Indianapolis;indians=Indians;indonesia=Indonesia;indonesian=Indonesian;indy=Indy;indymedia=Indymedia;infineon=Infineon;infiniti=Infiniti;influxdb=InfluxDB;infocus=InFocus;infoq=InfoQ;ingram=Ingram;innodb=InnoDB;inspiron=Inspiron;instacast=Instacast;instagram=Instagram;instashare=Instashare;intel=Intel+;intellij=IntelliJ;intensify=Intensify+;interpro=InterPro;inuyasha=Inuyasha;",
    ["io"] = ";io=IO;iops=IOPS;iot=IoT;iowa=Iowa;",
    ["ip"] = ";ip=IP;ipack=iPack;ipad=iPad;ipados=iPadOS;ipfs=IPFS;iphone=iPhone;iplc=IPLC;ipod=iPod;ipoe=IPoE;ipsec=IPSec,IPsec;ipswich=Ipswich;iptv=IPTV;",
    ["iq"] = ";iq=IQ;iqiyi=IQIYI;iqos=IQOS;iqr=IQR;",
    ["ir"] = ";iran=Iran;iranian=Iranian;iraq=Iraq;iraqi=Iraqi;ireland=Ireland;irene=Irene;irime=iRime;irish=Irish;irishman=Irishman;irr=IRR;irvine=Irvine;irving=Irving;irwin=Irwin;",
    ["is"] = ";isaac=Isaac;isabel=Isabel;isabella=Isabella;isaiah=Isaiah;isbn=ISBN;ishot=iShot;isis=Isis;islam=Islam;islamic=Islamic;israel=Israel;israeli=Israeli;israelis=Israelis;iss=ISS;issn=ISSN;istanbul=Istanbul;istat=iStat;",
    ["it"] = ";italian=Italian;italy=Italy;iterm=iTerm;ithaca=Ithaca;itunes=iTunes;",
    ["iv"] = ";ivan=Ivan;ivoire=Ivoire;",
    ["ja"] = ";jack=Jack+;jackie=Jackie;jackson=Jackson;jacksonville=Jacksonville;jacob=Jacob;jacobs=Jacobs;jacqueline=Jacqueline;jacques=Jacques;jacuzzi=Jacuzzi;jakarta=Jakarta;jamaica=Jamaica;james=James;jameson=Jameson;jamestown=Jamestown;jamie=Jamie;jane=Jane;janet=Janet;janice=Janice;janis=Janis;january=January;japan=Japan+;japanese=Japanese;jared=Jared;jarvis=Jarvis;jason=Jason;java=Java+;javascript=JavaScript;",
    ["jb"] = ";jboss=JBoss;",
    ["jd"] = ";jdbc=JDBC;",
    ["je"] = ";jean=Jean+;jeanne=Jeanne;jediswap=JediSwap;jeeves=Jeeves;jeff=Jeff;jefferson=Jefferson;jeffrey=Jeffrey;jekyll=Jekyll;jenkins=Jenkins;jenna=Jenna;jennifer=Jennifer;jennings=Jennings;jenny=Jenny+;jensen=Jensen;jeremiah=Jeremiah;jeremy=Jeremy;jerome=Jerome;jerry=Jerry;jerusalem=Jerusalem;jesse=Jesse;jessica=Jessica;jessie=Jessie;jesus=Jesus;jetbrains=JetBrains;jewish=Jewish;jews=Jews;",
    ["ji"] = ";jimmy=Jimmy+;jinja=Jinja;",
    ["jm"] = ";jmeter=JMeter;",
    ["jo"] = ";joan=Joan;joanna=Joanna;joanne=Joanne;joaquin=Joaquin;joel=Joel;joey=Joey;johan=Johan;johann=Johann;johannes=Johannes;johannesburg=Johannesburg;john=John;johnny=Johnny+;johns=Johns;johnson=Johnson;johnston=Johnston;jojo=JoJo;jolie=Jolie;jolla=Jolla;jonah=Jonah;jonas=Jonas;jonathan=Jonathan;jones=Jones;joplin=Joplin;jordan=Jordan;jorge=Jorge;jose=Jose;josef=Josef;joseph=Joseph;josephine=Josephine;joshua=Joshua;joyce=Joyce;",
    ["jp"] = ";jpeg=JPEG;jpy=JPY;",
    ["jq"] = ";jquery=jQuery;",
    ["jr"] = ";jrpg=JRPG;",
    ["js"] = ";js=JS;json=JSON;jsonl=JSONL;",
    ["jt"] = ";jtag=JTAG;",
    ["ju"] = ";juan=Juan;judaism=Judaism;judd=Judd;jude=Jude;judith=Judith;judy=Judy;jules=Jules;julia=Julia;julian=Julian;julie=Julie;juliet=Juliet;julio=Julio;julius=Julius;july=July;june=June;juno=Juno;jupiter=Jupiter;jupyter=Jupyter;justin=Justin;",
    ["jw"] = ";jwt=JWT;",
    ["ka"] = ";kafka=Kafka;kaiser=Kaiser+;kalamazoo=Kalamazoo;kaleidoscope=Kaleidoscope+;kane=Kane;kansas=Kansas;kanye=Kanye;kaplan=Kaplan;karabiner=Karabiner;karen=Karen;karl=Karl;kashmir=Kashmir;kaspersky=Kaspersky;kate=Kate;katex=KaTeX;katherine=Katherine;kathleen=Kathleen;kathmandu=Kathmandu;kathryn=Kathryn;kathy=Kathy;katie=Katie;katrina=Katrina;katy=Katy;katz=Katz;kauai=Kauai;kaufman=Kaufman;kawasaki=Kawasaki;kazaa=Kazaa;kazakhstan=Kazakhstan;",
    ["ke"] = ";keepassxc=KeepassXC;keith=Keith;keka=Keka;kelivo=Kelivo;keller=Keller;kellogg=Kellogg;kelly=Kelly;kendall=Kendall;kennedy=Kennedy;kenneth=Kenneth;kenny=Kenny;kensington=Kensington;kent=Kent;kentucky=Kentucky;kenwood=Kenwood;kenya=Kenya;kerala=Kerala;keras=Keras;kerr=Kerr;kerry=Kerry;kevin=Kevin;keycard=Keycard;keycastr=KeyCastr;keycue=KeyCue;keynes=Keynes;keypirinha=Keypirinha;",
    ["ki"] = ";kiev=Kiev;kimberly=Kimberly;kimi=Kimi;kinect=Kinect;kingston=Kingston;kioxia=KIOXIA;kirby=Kirby;kiribati=Kiribati;kirsten=Kirsten;kissimmee=Kissimmee;kitts=Kitts;kiwi=Kiwi;",
    ["kl"] = ";klaus=Klaus;klei=Klei;klein=Klein;",
    ["kn"] = ";knowles=Knowles;knox=Knox;knoxville=Knoxville;",
    ["ko"] = ";koajs=KoaJS;kobe=Kobe;koch=Koch;kodak=Kodak;kona=Kona;kong=Kong;koofr=Koofr;kook=KOOK;koopa=Koopa;korea=Korea;korean=Korean;korn=Korn;kosovo=Kosovo;kotlin=Kotlin;",
    ["kr"] = ";kraken=Kraken;kramer=Kramer;kris=Kris;krishna=Krishna;kristen=Kristen;kristin=Kristin;kruger=Kruger;",
    ["ku"] = ";kuaishou=Kuaishou;kubeadm=Kubeadm;kubernetes=Kubernetes;kucoin=KuCoin;kurdish=Kurdish;kuromis=Kuromis;kurt=Kurt;kuwait=Kuwait;",
    ["ky"] = ";kyc=KYC;kyocera=Kyocera;kyoto=Kyoto;kyrgyzstan=Kyrgyzstan;",
    ["la"] = ";lafayette=Lafayette;lakeland=Lakeland;lakers=Lakers;lakewood=Lakewood;lamar=Lamar;lambert=Lambert;lamborghini=Lamborghini;lamda=LaMDA;lancashire=Lancashire;lancaster=Lancaster;langchain=LangChain;lange=Lange;langserve=LangServe;langsmith=LangSmith;lansing=Lansing;laos=Laos;laotian=Laotian;lara=Lara;laravel=Laravel;larry=Larry;lars=Lars;larsen=Larsen;larson=Larson;latex=LaTeX+;latexian=LaTeXian;latin=Latin;latina=Latina;latinas=Latinas;latino=Latino;latvia=Latvia;latvian=Latvian;launchpad=Launchpad+;laura=Laura;lauren=Lauren;laurence=Laurence;laurent=Laurent;laurie=Laurie;lavigne=Lavigne;lawrence=Lawrence;lawson=Lawson;",
    ["ld"] = ";ldap=LDAP;",
    ["le"] = ";leah=Leah;leancloud=LeanCloud;lebanese=Lebanese;lebanon=Lebanon;leeds=Leeds;leetcode=LeetCode;lego=Lego;lehigh=Lehigh;leica=Leica;leicester=Leicester;leicestershire=Leicestershire;leigh=Leigh;leipzig=Leipzig;lena=Lena;lennon=Lennon;lenny=Lenny;lenovo=Lenovo;leon=Leon;leonard=Leonard;leonardo=Leonardo;leone=Leone;leroy=Leroy;lesbo=Lesbo;lesbos=Lesbos;leslie=Leslie;lesotho=Lesotho;lester=Lester;leveldb=LevelDB;levi=Levi;levine=Levine;lewis=Lewis+;lexar=Lexar;lexington=Lexington;lexisnexis=LexisNexis;",
    ["lg"] = ";lgbt=LGBT;lgbtq=LGBTQ;lgpl=LGPL;lgtm=LGTM;",
    ["li"] = ";liam=Liam;libby=Libby;liberia=Liberia;libra=Libra;librechat=LibreChat;libreoffice=LibreOffice;librewolf=LibreWolf;libya=Libya;libyan=Libyan;liechtenstein=Liechtenstein;lifo=LIFO;lightroom=Lightroom;lillian=Lillian;lilly=Lilly;lima=Lima;lincoln=Lincoln;lincolnshire=Lincolnshire;linda=Linda;lindsay=Lindsay;lindsey=Lindsey;lineageos=LineageOS;linkedin=LinkedIn;linkin=Linkin;linksys=Linksys;linus=Linus;linux=Linux;lionel=Lionel;lipitor=Lipitor;lisa=Lisa;lisbon=Lisbon;litecoin=Litecoin;lithuania=Lithuania;lithuanian=Lithuanian;livereload=LiveReload;liverpool=Liverpool;livingston=Livingston;",
    ["ll"] = ";llama=LLaMA+;lldb=LLDB;lloyd=Lloyd;llvm=LLVM;",
    ["lm"] = ";lmao=LMAO;lmarena=LMArena;",
    ["lo"] = ";lobehub=LobeHub;locke=Locke;lockscreen=LockScreen;logan=Logan;logitech=Logitech;logseq=Logseq;lohan=Lohan;lois=Lois;loki=Loki;lola=Lola;lolita=Lolita;london=London;lopez=Lopez;lora=Lora;loren=Loren;lorenzo=Lorenzo;lori=Lori;lorraine=Lorraine;lortab=Lortab;louis=Louis;louise=Louise;louisiana=Louisiana;louisville=Louisville;lowe=Lowe;lowell=Lowell;",
    ["ls"] = ";lstm=LSTM;",
    ["lt"] = ";ltpo=LTPO;ltsc=LTSC;",
    ["lu"] = ";lubbock=Lubbock;lucas=Lucas;lucy=Lucy;ludwig=Ludwig;luis=Luis;luke=Luke;luna=Luna;lunarvim=LunarVim;lund=Lund;luther=Luther;lutheran=Lutheran;luton=Luton;luxembourg=Luxembourg;",
    ["lv"] = ";lv=LV;",
    ["ly"] = ";lydia=Lydia;lynn=Lynn;lynne=Lynne;lyon=Lyon;lyons=Lyons;lyricsx=LyricsX;",
    ["ma"] = ";ma=MA;macao=Macao;macappdeals=MacAppDeals;macau=Macau;macbook=MacBook;macdonald=MacDonald;macedonia=Macedonia;macid=MacID;macintosh=Macintosh+;mack=Mack;mackay=Mackay;mackenzie=Mackenzie;macmillan=Macmillan;macos=macOS;macports=MacPorts;macquarie=Macquarie;mactips=MacTips;mactype=MacType;macvim=MacVim;macworld=Macworld;macy=Macy;madagascar=Madagascar;madam=Madam+;madame=Madame+;madison=Madison;madonna=Madonna;madrid=Madrid;mae=MAE;maeve=Maeve;magellan=Magellan;magsafe=MagSafe;maharashtra=Maharashtra;mailbox=Mailbox+;mailfence=Mailfence;maine=Maine;makerdao=MakerDAO;malaga=Malaga;malawi=Malawi;malay=Malay;malaysia=Malaysia;malaysian=Malaysian;malcolm=Malcolm;maldives=Maldives;mali=Mali;malibu=Malibu;mallorca=Mallorca;malone=Malone;malta=Malta;maltese=Maltese;manchester=Manchester;manhattan=Manhattan;manico=Manico;manila=Manila+;manitoba=Manitoba;manjaro=Manjaro;mann=Mann;mansfield=Mansfield;manson=Manson;manuel=Manuel;maori=Maori;mappa=MAPPA;mapquest=MapQuest;mara=Mara;march=March+;marcia=Marcia;marco=Marco;marcos=Marcos;marcus=Marcus;margaret=Margaret;maria=Maria+;mariadb=MariaDB;mariah=Mariah;marian=Marian;mariana=Mariana;marianne=Marianne;marie=Marie;marietta=Marietta;marilyn=Marilyn;marin=Marin;marines=Marines;marino=Marino;mario=Mario;marion=Marion;markdown=Markdown+;markmywords=MarkMyWords;markus=Markus;marlboro=Marlboro;marlborough=Marlborough;marley=Marley;marquette=Marquette;mars=Mars;marsedit=MarsEdit;marshall=Marshall;martha=Martha;martin=Martin+;martinez=Martinez;martinique=Martinique;marty=Marty;marvell=Marvell;marvin=Marvin;marx=Marx;marxist=Marxist;mary=Mary;maryland=Maryland;maserati=Maserati;mason=Mason+;massachusetts=Massachusetts;massey=Massey;mastercard=Mastercard+;mathjax=MathJax;mathml=MathML;mathtype=Mathtype;matlab=MATLAB,Matlab;matthew=Matthew;matthews=Matthews+;matthias=Matthias;maui=Maui;maureen=Maureen;maurice=Maurice;mauritania=Mauritania;mauritius=Mauritius;maven=Maven+;maxmind=MaxMind;maxtor=Maxtor;maxwell=Maxwell;mayer=Mayer;mayotte=Mayotte;mazda=Mazda;",
    ["mc"] = ";mcafee=McAfee;mcbride=McBride;mccafe=McCafe;mccain=McCain;mccarthy=McCarthy;mccartney=McCartney;mccormick=McCormick;mccoy=McCoy;mcdonald=McDonald;mcdowell=McDowell;mcgee=McGee;mcgill=McGill;mcgraw=McGraw;mcgregor=McGregor;mcguire=McGuire;mckenzie=McKenzie;mckinney=McKinney;mclaren=McLaren;mclean=McLean;mcmahon=McMahon;",
    ["me"] = ";meade=Meade;medford=Medford;mediatek=MediaTek;medicaid=Medicaid+;medicare=Medicare+;medina=Medina;megan=Megan;meilisearch=Meilisearch;meituan=Meituan;melanie=Melanie;melbourne=Melbourne;melinda=Melinda;melissa=Melissa;mellon=Mellon;melvin=Melvin;melvor=Melvor;memcached=Memcached;memphis=Memphis;mencius=Mencius;mercedes=Mercedes;merck=Merck;meredith=Meredith;mero=Mero;merriam=Merriam;merrill=Merrill;messari=Messari;messenger=Messenger+;messiah=Messiah+;meta=Meta+;metacritic=Metacritic;metamask=MetaMask;meteora=Meteora;methodist=Methodist;mexican=Mexican;mexicans=Mexicans;mexico=Mexico;",
    ["mi"] = ";miami=Miami;micah=Micah;michael=Michael;michaels=Michaels;michel=Michel;michele=Michele;michelle=Michelle;michigan=Michigan;microchip=Microchip+;micronesia=Micronesia;microsoft=Microsoft;middlesex=Middlesex;middleton=Middleton;middletown=Middletown;midi=MIDI;midjourney=Midjourney;midwest=Midwest;mifflin=Mifflin;miguel=Miguel;milan=Milan;milano=Milano;mildred=Mildred;milford=Milford;miller=Miller+;milton=Milton;milwaukee=Milwaukee;mimestream=Mimestream;mindnode=MindNode;minecraft=Minecraft;ming=Ming;minikube=Minikube;minimax=MiniMax+;minio=MinIO;minions=Minions+;minneapolis=Minneapolis;minnesota=Minnesota;minnie=Minnie;mips=MIPS;miquelon=Miquelon;miranda=Miranda;mirtle=Mirtle;miss=Miss+;mississauga=Mississauga;mississippi=Mississippi;missouri=Missouri;misswarmj=MissWarmJ;mister=Mister+;mistral=Mistral+;mitchell=Mitchell;mitm=MitM;miui=MIUI;",
    ["ml"] = ";ml=ML;mlb=MLB;mlp=MLP;",
    ["mo"] = ";mobadiff=MobaDiff;mobatexteditor=MobaTextEditor;mobaxterm=MobaXterm;mobil=Mobil;moby=Moby;moe=MoE;mohammed=Mohammed;mojave=Mojave;mojito=Mojito;moke=Moke;moldova=Moldova;molly=Molly+;moltbot=Moltbot;mona=Mona;monaco=Monaco;monday=Monday;mondays=Mondays;monero=Monero;moneywiz=MoneyWiz;mongodb=MongoDB;mongolia=Mongolia;mongoose=Mongoose+;monica=Monica;monroe=Monroe;montague=Montague;montana=Montana;monte=Monte;montenegro=Montenegro;monterey=Monterey;montgomery=Montgomery;montreal=Montreal;montserrat=Montserrat;moom=Moom;moore=Moore;morales=Morales;moran=Moran;morgan=Morgan;mormon=Mormon;moroccan=Moroccan;morocco=Morocco+;morris=Morris;morrison=Morrison;morse=Morse;morton=Morton;morty=Morty;moscow=Moscow;moses=Moses;moslem=Moslem;mothra=Mothra;motorola=Motorola;motrix=Motrix;mozambique=Mozambique;mozart=Mozart;mozilla=Mozilla;",
    ["mp"] = ";mplayerx=MplayerX;mpls=MPLS;mpv=MPV;",
    ["mq"] = ";mqtt=MQTT;",
    ["mr"] = ";mrna=mRNA;",
    ["ms"] = ";msata=mSATA;msc=MSc;msdn=MSDN;mse=MSE;msvc=MSVC;",
    ["mu"] = ";mueller=Mueller;muhammad=Muhammad;mumbai=Mumbai;munich=Munich;murakami=Murakami;murphy=Murphy;murray=Murray;musixmatch=Musixmatch;musk=Musk+;muslim=Muslim;muslims=Muslims;",
    ["mv"] = ";mvvm=MVVM;",
    ["my"] = ";myanmar=Myanmar;mybatis=MyBatis;myisam=MyISAM;mysql=MySQL;",
    ["na"] = ";na=NA;nacos=Nacos;nagoya=Nagoya;nairobi=Nairobi;namecheap=NameCheap;namesilo=NameSilo;namibia=Namibia;nancy=Nancy;naomi=Naomi;napa=NAPA;naples=Naples;napoleon=Napoleon+;narnia=Narnia;nasa=NASA;nascar=NASCAR;nasdaq=NASDAQ;nash=Nash;nashville=Nashville;nassau=Nassau;nat=NAT+;natalie=Natalie;natasha=Natasha;nathan=Nathan;nathaniel=Nathaniel;nato=NATO;nauru=Nauru;nav=NAV+;navajo=Navajo;navicat=Navicat;nazi=Nazi;nazis=Nazis;nazism=Nazism;",
    ["nc"] = ";ncaa=NCAA;",
    ["ne"] = ";nebraska=Nebraska;nederland=Nederland;nederlands=Nederlands;negro=Negro+;neil=Neil;nelson=Nelson+;neovim=Neovim;nepal=Nepal;neptune=Neptune;nestjs=NestJS;netbsd=NetBSD;netdata=Netdata;netflix=Netflix;netgear=NETGEAR;netherlands=Netherlands;netlify=Netlify;netscape=Netscape;netsetman=NetSetMan;nevada=Nevada;neville=Neville;nevis=Nevis;newapi=NewAPI;newark=Newark;newbury=Newbury;newcastle=Newcastle;newfoundland=Newfoundland;newman=Newman;newport=Newport;newsweek=Newsweek;nexitally=Nexitally;nextag=NexTag;",
    ["nf"] = ";nfl=NFL;",
    ["ng"] = ";ng=NG;ngff=NGFF;nginx=Nginx;",
    ["nh"] = ";nhl=NHL;",
    ["ni"] = ";niagara=Niagara;nic=NIC;nicaragua=Nicaragua;nicholas=Nicholas;nichols=Nichols;nicholson=Nicholson;nickelback=Nickelback;nicolas=Nicolas;nicole=Nicole;niconico=Niconico;nielsen=Nielsen;nigel=Nigel;niger=Niger;nigeria=Nigeria;nigerian=Nigerian;nightwish=Nightwish;nike=Nike;nikki=Nikki;nikon=Nikon;nile=Nile;nina=Nina;nintendo=Nintendo;nio=NIO;niue=Niue;nixon=Nixon;nixos=NixOS;",
    ["nm"] = ";nmap=Nmap;",
    ["no"] = ";noah=Noah;nobel=Nobel;noita=Noita;noizio=Noizio;nokia=Nokia;nolan=Nolan;nora=Nora;norah=Norah;nordic=Nordic;norfolk=Norfolk;noria=Noria;norma=Norma;norman=Norman;normans=Normans;norris=Norris;northampton=Northampton;northumberland=Northumberland;norton=Norton;norway=Norway;norwegian=Norwegian;norwich=Norwich;norwood=Norwood;nosql=NoSQL;notebooklm=NotebookLM;notepad=Notepad+;notion=Notion+;nottingham=Nottingham;nottinghamshire=Nottinghamshire;novelai=NovelAI;novell=Novell;november=November;",
    ["np"] = ";npu=NPU;npv=NPV;",
    ["ns"] = ";nsfw=NSFW;",
    ["nt"] = ";ntfs=NTFS;",
    ["nu"] = ";nuevo=Nuevo;numpy=NumPy;nunavut=Nunavut;nust=Nust;nuxt=Nuxt;",
    ["nv"] = ";nvalt=nvALT;nvdia=Nvdia;nvidia=NVIDIA;nvim=Nvim;nvme=NVMe;",
    ["ny"] = ";nyse=NYSE;nyu=NYU;",
    ["oa"] = ";oahu=Oahu;oakland=Oakland;oakley=Oakley;oakwood=Oakwood;oauth=OAuth;",
    ["oc"] = ";oc=OC;ocaml=OCaml;oceanbase=OceanBase;oceania=Oceania;ocsp=OCSP;october=October;octocat=Octocat;",
    ["od"] = ";ode=ODE+;oder=Oder;odessa=Odessa;odysee=Odysee;odyssey=Odyssey+;",
    ["oe"] = ";oecd=OECD;oedipus=Oedipus;",
    ["of"] = ";office=Office+;",
    ["og"] = ";ogden=Ogden;",
    ["oh"] = ";ohio=Ohio;",
    ["ok"] = ";ok=OK+;oklahoma=Oklahoma;okr=OKR;",
    ["ol"] = ";oldham=Oldham;oled=OLED;oliver=Oliver;olivia=Olivia;olivier=Olivier;ollama=Ollama;ols=OLS;olsen=Olsen;olson=Olson;olympia=Olympia;olympic=Olympic;olympics=Olympics;olympus=Olympus;",
    ["om"] = ";omaha=Omaha;oman=Oman;omar=Omar;omarchy=Omarchy;ommwriter=OmmWriter;omnifocus=OmniFocus;omnigraffle=OmniGraffle;omnioutliner=OmniOutliner;omniplan=OmniPlan;",
    ["on"] = ";onedrive=OneDrive;onekey=OneKey;onenote=OneNote;oneplus=OnePlus;onnx=ONNX;ontario=Ontario;",
    ["op"] = ";op=OP;openai=OpenAI;openbsd=OpenBSD;opencat=OpenCat;opencc=OpenCC;openclash=OpenClash;openclaw=OpenClaw;opencode=OpenCode;opencv=OpenCV;openfeign=OpenFeign;opengl=OpenGL;openid=OpenID;openjdk=OpenJDK;openoffice=OpenOffice;openrouter=OpenRouter;opensea=OpenSea;opensearch=OpenSearch;openstreetmap=OpenStreetMap;opensuse=openSUSE;opentofu=OpenTofu;openwrt=OpenWrt;ophelia=Ophelia;oppenheimer=Oppenheimer;oppo=OPPO;oprah=Oprah;optfine=OptFine;optimism=Optimism+;",
    ["or"] = ";orbiter=Orbiter+;orbitz=Orbitz;oregon=Oregon;originos=OriginOS;orion=Orion;orlando=Orlando;",
    ["os"] = ";os=OS;osaka=Osaka;osama=Osama;osborne=Osborne;oscar=Oscar;oschina=OSCHINA;oslo=Oslo;osmand=OsmAnd;",
    ["ot"] = ";ottawa=Ottawa;",
    ["ou"] = ";outkast=Outkast;outlook=Outlook+;",
    ["ow"] = ";owen=Owen;owens=Owens;",
    ["ox"] = ";oxford=Oxford+;oxfordshire=Oxfordshire;oxley=Oxley;",
    ["pa"] = ";paas=PaaS;pablo=Pablo;paddleocr=PaddleOCR;pagerank=PageRank;paige=Paige;paintcode=PaintCode;pakistan=Pakistan;pakistani=Pakistani;palau=Palau;palestine=Palestine;palestinian=Palestinian;palestinians=Palestinians;palma=Palma;palo=Palo;palworld=Palworld;pamela=Pamela;panama=Panama+;panamera=Panamera;panasonic=Panasonic;pancakeswap=PancakeSwap;panews=PANews;paolo=Paolo;papermod=PaperMod;papua=Papua;paraguay=Paraguay;paris=Paris;parker=Parker+;parkinson=Parkinson;pasadena=Pasadena;pascal=Pascal+;patagonia=Patagonia;patel=Patel;paterson=Paterson;patreon=Patreon;patricia=Patricia;patrick=Patrick;patterson=Patterson;patti=Patti;patton=Patton;paul=Paul;paula=Paula;pauline=Pauline;paulo=Paulo;paxil=Paxil;paxlovid=Paxlovid;payne=Payne;paypal=PayPal;",
    ["pb"] = ";pb=PB;",
    ["pc"] = ";pc=PC;pca=PCA;pcdn=PCDN;pcie=PCIe;pcmcia=PCMCIA;pcr=PCR;",
    ["pd"] = ";pde=PDE;pdfs=PDFs;",
    ["pe"] = ";pe=PE;pearce=Pearce;pearson=Pearson;pedro=Pedro;pegasus=Pegasus;peggy=Peggy;pembroke=Pembroke;pennsylvania=Pennsylvania;penny=Penny+;pensacola=Pensacola;pentium=Pentium;peoria=Peoria;pepsi=Pepsi;perez=Perez;perkins=Perkins;perl=Perl;permute=Permute+;perplexity=Perplexity+;persia=Persia;persian=Persian;perth=Perth;peru=Peru;peruvian=Peruvian;peter=Peter+;peters=Peters;petersburg=Petersburg;petersen=Petersen;peterson=Peterson;",
    ["pf"] = ";pfizer=Pfizer;",
    ["pg"] = ";pgsql=pgSQL;",
    ["ph"] = ";ph=pH;phelps=Phelps;phev=PHEV;phil=Phil;philadelphia=Philadelphia;philip=Philip;philippe=Philippe;philippine=Philippine;philippines=Philippines;philips=Philips;phillies=Phillies;phillip=Phillip;phillips=Phillips;philly=Philly;phoebe=Phoebe+;photodesk=PhotoDesk;photoshop=Photoshop;phpbb=phpBB;phpstorm=PhpStorm;phuket=Phuket;phyllis=Phyllis;",
    ["pi"] = ";picasso=Picasso;picatext=Picatext;pictureview=PictureView;pid=PID;pierre=Pierre;pikachu=Pikachu;pilates=Pilates;pingwest=PingWest;pinterest=Pinterest;pionex=Pionex;pisces=Pisces;pitcairn=Pitcairn;pitt=Pitt;pittsburgh=Pittsburgh;pixar=Pixar;pixel=Pixel+;pixelmator=Pixelmator;pixijs=PixiJS;",
    ["pk"] = ";pk=PK;pkgbuild=PKGBUILD;",
    ["pl"] = ";plantuml=PlantUML;plato=Plato;plausible=Plausible+;playstation=PlayStation+;playwright=Playwright+;pluto=Pluto;plymouth=Plymouth;",
    ["pm"] = ";pmi=PMI;",
    ["pn"] = ";pnl=PnL;",
    ["po"] = ";pokemon=Pokemon;poland=Poland;polaroid=Polaroid;pole=Pole+;polish=Polish+;polk=Polk;polkadot=Polkadot;polly=Polly;polygon=Polygon+;polygonscan=PolygonScan;polymarket=Polymarket;polynesia=Polynesia;pontiac=Pontiac;poole=Poole;pop=POP+;popcap=PopCap;popclip=PopClip;pornhub=Pornhub;porsche=Porsche+;portland=Portland;porto=Porto;portsmouth=Portsmouth;portugal=Portugal;portuguese=Portuguese;posix=POSIX;postgres=Postgres;postgresql=PostgreSQL;posthog=PostHog;potplayer=PotPlayer;powell=Powell;powerbook=PowerBook;powerpack=PowerPack;powerpc=PowerPC;powerpoint=PowerPoint;powershell=PowerShell;",
    ["pp"] = ";ppi=PPI;pppoe=PPPoE;",
    ["pr"] = ";prada=Prada;prague=Prague;premiere=Premiere+;prescott=Prescott;presearch=PreSearch;presley=Presley;preston=Preston;pretoria=Pretoria;prettier=Prettier;pricegrabber=PriceGrabber;pricerunner=PriceRunner;princeton=Princeton;principe=Principe;printscreen=PrintScreen;privoxy=Privoxy;prometheus=Prometheus;promotee=Promotee;proquest=ProQuest;protestant=Protestant+;protonmail=ProtonMail;provence=Provence;proxifier=Proxifier;proxychains=ProxyChains;proxyman=Proxyman;prozac=Prozac;",
    ["ps"] = ";ps=PS;",
    ["pt"] = ";ptal=PTAL;",
    ["pu"] = ";pubg=PUBG;pueblo=Pueblo+;pulumi=Pulumi;punjab=Punjab;punta=Punta;puppeteer=Puppeteer+;purdue=Purdue;putin=Putin;putnam=Putnam;putty=PuTTY+;",
    ["py"] = ";pycharm=PyCharm;pyongyang=Pyongyang;pypi=PyPI;python=Python+;pytorch=PyTorch;pywebio=PyWebIO;",
    ["qa"] = ";qa=QA;qatar=Qatar;",
    ["qb"] = ";qbittorrent=qBittorrent;",
    ["qo"] = ";qoder=Qoder;qomolangma=Qomolangma;",
    ["qq"] = ";qq=QQ;",
    ["qr"] = ";qr=QR;",
    ["qs"] = ";qspace=QSpace;",
    ["qu"] = ";qualcomm=Qualcomm;quantumult=Quantumult;quebec=Quebec;queensland=Queensland;quic=QUIC;quicklook=QuickLook;quicktime=QuickTime;quincy=Quincy;quinn=Quinn;quitter=Quitter+;quiver=Quiver+;quora=Quora;",
    ["qw"] = ";qwen=Qwen;qwert=QWERT;qwik=Qwik;",
    ["ra"] = ";rabbitmq=RabbitMQ;rachel=Rachel;radeon=Radeon;radiohead=Radiohead;radisson=Radisson;rafael=Rafael;rag=RAG+;raid=RAID+;rajasthan=Rajasthan;rajesh=Rajesh;raleigh=Raleigh;rammstein=Rammstein;ramon=Ramon;ramones=Ramones;ramsey=Ramsey;randall=Randall;randolph=Randolph;raphael=Raphael;raton=Raton;raycast=Raycast;raydium=Raydium;raymond=Raymond;",
    ["rd"] = ";rdio=Rdio;",
    ["re"] = ";react=React+;readability=Readability+;readkit=Readkit;reagan=Reagan;realtek=Realtek;realtor=Realtor;realtors=Realtors;rebecca=Rebecca;reddit=Reddit;redis=Redis;redmi=Redmi;redmond=Redmond;reese=Reese;reged=RegEd;regina=Regina;reid=Reid;reiki=Reiki;reilly=Reilly;remington=Remington;renault=Renault;renee=Renee;renesas=Renesas;reno=Reno;rescuetime=RescueTime;reserveamerica=ReserveAmerica;resharper=ReSharper;rest=REST+;restful=RESTful+;reuters=Reuters;reyes=Reyes;reynolds=Reynolds;",
    ["rf"] = ";rfcs=RFCs;rfid=RFID;",
    ["rh"] = ";rhel=RHEL;rhode=Rhode;rhodes=Rhodes;",
    ["ri"] = ";ricardo=Ricardo;richard=Richard;richards=Richards;richardson=Richardson;richie=Richie;richland=Richland;richmond=Richmond;richter=Richter;ricoh=Ricoh;rihanna=Rihanna;rimworld=RimWorld;rion=RION;ripley=Ripley;risc=RISC;rita=Rita;ritchie=Ritchie;rivera=Rivera;riviera=Riviera+;",
    ["rm"] = ";rmb=RMB;rms=RMS;rmse=RMSE;",
    ["rn"] = ";rnn=RNN;",
    ["ro"] = ";roa=ROA;roanoke=Roanoke;robbins=Robbins;robert=Robert;roberto=Roberto;roberts=Roberts;robertson=Robertson;robin=Robin+;robinson=Robinson;roc=ROC+;roche=Roche;rochester=Rochester;rocketmq=RocketMQ;rockford=Rockford;rockies=Rockies;rockport=Rockport;rocksdb=RocksDB;rockville=Rockville;rockwell=Rockwell;rodgers=Rodgers;rodney=Rodney;rodriguez=Rodriguez;roe=ROE+;rogers=Rogers;roi=ROI;roland=Roland;roma=Roma;roman=Roman+;romania=Romania;romanian=Romanian;romans=Romans;rome=Rome;romeo=Romeo+;ronald=Ronald;ronnie=Ronnie;roosevelt=Roosevelt;ros=ROS;rosa=Rosa;rose=Rose+;rosen=Rosen;rosenberg=Rosenberg;rosetta=Rosetta;ross=Ross;rossi=Rossi;roswell=Roswell;roth=Roth;rotterdam=Rotterdam;routeros=RouterOS;rowe=Rowe;rowling=Rowling;royce=Royce;",
    ["rp"] = ";rpc=RPC;",
    ["rs"] = ";rsshub=RSSHub;",
    ["rt"] = ";rtos=RTOS;rtsp=RTSP;",
    ["ru"] = ";rubymine=RubyMine;rudolph=Rudolph;rudy=Rudy;rumsfeld=Rumsfeld;rupert=Rupert;russell=Russell;russia=Russia;russian=Russian;russians=Russians;rust=Rust+;rustdesk=RustDesk;rustrover=RustRover;rutgers=Rutgers;ruth=Ruth;rutland=Rutland;",
    ["rw"] = ";rwanda=Rwanda;",
    ["ry"] = ";ryan=Ryan;ryder=Ryder;ryzen=Ryzen;",
    ["sa"] = ";saab=Saab;saas=SaaS;sabbath=Sabbath+;sacramento=Sacramento;saddam=Saddam;safari=Safari+;sagem=Sagem;sagernet=SagerNet;sagittarius=Sagittarius;sahara=Sahara;sakai=Sakai;salem=Salem;salesforce=Salesforce;salisbury=Salisbury;salomon=Salomon;salvador=Salvador;salzburg=Salzburg;samantha=Samantha;samoa=Samoa;samson=Samson;samsung=Samsung;samuel=Samuel;san=SAN;sanchez=Sanchez;sandra=Sandra;sandy=Sandy+;sanedesk=SaneDesk;sanford=Sanford;sanskrit=Sanskrit;santa=Santa;santana=Santana;santiago=Santiago;sap=SAP+;sara=Sara;sarah=Sarah;sarasota=Sarasota;saratoga=Saratoga;sarbanes=Sarbanes;sars=SARS;sas=SAS;saskatchewan=Saskatchewan;sat=SAT+;sata=SATA;satan=Satan;saturday=Saturday;saturdays=Saturdays;saturn=Saturn;saucony=Saucony;saudi=Saudi;saul=Saul;sauvignon=Sauvignon;saxon=Saxon;",
    ["sc"] = ";scala=Scala;scandinavia=Scandinavia;scandinavian=Scandinavian;scarborough=Scarborough;schmidt=Schmidt;schneider=Schneider;schultz=Schultz;schwartz=Schwartz;schwarzenegger=Schwarzenegger;scientology=Scientology;scipy=SciPy;scm=SCM;scooby=Scooby;scorpio=Scorpio;scotland=Scotland;scots=Scots;scott=Scott;scottish=Scottish;scottsdale=Scottsdale;scrapbook=Scrapbook+;screenfloat=ScreenFloat;screenflow=ScreenFlow;scrivener=Scrivener+;",
    ["sd"] = ";sd=SD;sddm=SDDM;",
    ["se"] = ";seagate=Seagate;seahawks=Seahawks;sean=Sean;searxng=SearXNG;seattle=Seattle;sebastian=Sebastian;sedona=Sedona;seedance=Seedance;segger=SEGGER;segmentfault=SegmentFault;seiko=Seiko;selenium=Selenium+;sem=SEM;seneca=Seneca;senegal=Senegal;sennheiser=Sennheiser;seoul=Seoul;september=September;sequelize=Sequelize;sequoia=Sequoia+;serbia=Serbia;serbian=Serbian;serena=Serena;servercat=ServerCat;setapp=Setapp;seth=Seth;seville=Seville;seychelles=Seychelles;seymour=Seymour;",
    ["sf"] = ";sftp=SFTP;",
    ["sg"] = ";sgd=SGD;",
    ["sh"] = ";shadcn=Shadcn;shadowrocket=Shadowrocket;shadowsocks=Shadowsocks;shakespeare=Shakespeare;shakespearean=Shakespearean;shane=Shane;shania=Shania;shannon=Shannon;shapiro=Shapiro;shardingsphere=ShardingSphere;sharepoint=SharePoint;sharex=ShareX;sharon=Sharon;shaun=Shaun;shaw=Shaw;shawn=Shawn;sheehan=Sheehan;sheeran=Sheeran;sheffield=Sheffield;shelby=Shelby;sheldon=Sheldon;shelley=Shelley;sheraton=Sheraton;sheridan=Sheridan;sherlock=Sherlock;sherman=Sherman;sherwood=Sherwood;shimano=Shimano;shinedown=Shinedown;shirley=Shirley;shopify=Shopify;shottr=Shottr;shrek=Shrek;shreveport=Shreveport;shropshire=Shropshire;",
    ["si"] = ";si=SI;siberian=Siberian;sicily=Sicily;sidney=Sidney;siena=Siena;sigmaos=SigmaOS;simd=SIMD;simmons=Simmons;simon=Simon;simone=Simone;simplenote=Simplenote;simpson=Simpson;simpsons=Simpsons;sims=Sims;sinatra=Sinatra;sinclair=Sinclair;singapore=Singapore;singh=Singh;sion=Sion;sioux=Sioux;sip=SIP+;siri=Siri;sirius=Sirius;",
    ["sk"] = ";skye=Skye;skype=Skype+;",
    ["sl"] = ";slack=Slack+;slicy=Slicy;sloan=Sloan;slovak=Slovak;slovakia=Slovakia;slovenia=Slovenia;slovenian=Slovenian;slurm=Slurm;",
    ["sm"] = ";smb=SMB;smith=Smith+;smtp=SMTP;",
    ["sn"] = ";snagit=Snagit;snapdragon=Snapdragon+;snmp=SNMP;snyder=Snyder;",
    ["so"] = ";soc=SoC;socks=SOCKS+;sofia=Sofia;sogouspider=SogouSpider;soho=SOHO;solana=Solana;solidity=Solidity+;solidjs=SolidJS;solomon=Solomon;solscan=Solscan;somalia=Somalia;sonia=Sonia;sonny=Sonny+;sonoma=Sonoma;sony=Sony;sophia=Sophia;sourceforge=SourceForge;sourcemonitor=SourceMonitor;sourcetree=Sourcetree;southampton=Southampton;",
    ["sp"] = ";spacex=SpaceX;spain=Spain;spanish=Spanish;spark=Spark+;sparkbox=Sparkbox;sparrow=Sparrow+;speedtest=Speedtest;spiritfarer=Spiritfarer;spokane=Spokane;spongebob=SpongeBob;spotify=Spotify;springfield=Springfield;spss=SPSS;",
    ["sq"] = ";sqlalchemy=SQLAlchemy;sqlite=SQLite;squarepants=SquarePants;",
    ["sr"] = ";sram=SRAM;",
    ["ss"] = ";ssid=SSID;",
    ["st"] = ";stacey=Stacey;stacksocial=StackSocial;stacy=Stacy;stafford=Stafford;staffordshire=Staffordshire;staind=Staind;stamford=Stamford;stan=Stan;stanford=Stanford;stanley=Stanley;stanton=Stanton;starbucks=Starbucks;stargate=Stargate;starknet=Starknet;starlark=Starlark;starlink=Starlink;staten=Staten;steam=Steam+;steamos=SteamOS;steele=Steele;steelers=Steelers;stefan=Stefan;stefani=Stefani;steiner=Steiner;stella=Stella;stem=STEM+;stephan=Stephan;stephanie=Stephanie;stephen=Stephen;stephens=Stephens;steve=Steve;steven=Steven;stevens=Stevens;stevenson=Stevenson;stevie=Stevie;stewart=Stewart;stirling=Stirling;stockholm=Stockholm;stockton=Stockton;storj=Storj;strapi=Strapi;stratford=Stratford;strauss=Strauss;stuart=Stuart;stuttgart=Stuttgart;",
    ["su"] = ";substack=Substack;sudan=Sudan;sudbury=Sudbury;suffolk=Suffolk;sugababes=Sugababes;sullivan=Sullivan;sumatra=Sumatra;sundance=Sundance;sunday=Sunday;sundays=Sundays;suns=Suns;supabase=Supabase;superlist=Superlist;superpages=SuperPages;suriname=Suriname;surrealdb=SurrealDB;susan=Susan;sushiswap=SushiSwap;susie=Susie;sussex=Sussex;sutherland=Sutherland;sutton=Sutton;suvs=SUVs;suzanne=Suzanne;suzuki=Suzuki;",
    ["sv"] = ";svalbard=Svalbard;sven=Sven;svenska=Svenska;svm=SVM;",
    ["sw"] = ";swagger=Swagger+;swansea=Swansea;swarovski=Swarovski;swaziland=Swaziland;swede=Swede+;sweden=Sweden;swedish=Swedish;sweeney=Sweeney;swift=SWIFT,Swift+;swiftui=SwiftUI;swindon=Swindon;swiss=Swiss;switzerland=Switzerland;swot=SWOT;",
    ["sy"] = ";sydney=Sydney;sylvia=Sylvia;symbian=Symbian;symfony=Symfony;syncthing=Syncthing;syracuse=Syracuse;syria=Syria;syrian=Syrian;",
    ["ta"] = ";tableplus=TablePlus;tabnine=Tabnine;tacoma=Tacoma;tahiti=Tahiti;tahoe=Tahoe;tailscale=Tailscale;tailwind=Tailwind+;taipei=Taipei;taiwan=Taiwan;tajikistan=Tajikistan;talbot=Talbot;taliban=Taliban;tallahassee=Tallahassee;tamiflu=Tamiflu;tamil=Tamil;tampa=Tampa;tanya=Tanya;tanzania=Tanzania;taobao=Taobao;taptap=TapTap;targus=Targus;tasmania=Tasmania;tate=Tate;tauri=Tauri;taurus=Taurus;taylor=Taylor;",
    ["td"] = ";tdengine=TDengine;",
    ["te"] = ";teamcity=TeamCity;teams=Teams+;teamviewer=TeamViewer;techweb=TechWeb;tehran=Tehran;teleflora=Teleflora;telegram=Telegram+;telnet=Telnet+;telstra=Telstra;tempe=Tempe;temu=Temu;tencent=Tencent;tenerife=Tenerife;tennessee=Tennessee;tensorflow=TensorFlow;teresa=Teresa;termius=Termius;termux=Termux;terraform=Terraform;terraria=Terraria;terri=Terri;tesla=Tesla;testflight=TestFlight;tether=Tether+;tetris=Tetris;texans=Texans;texas=Texas;texshop=Texshop;textastic=Textastic;textexpander=TextExpander;textmate=TextMate;textwrangler=TextWrangler;",
    ["th"] = ";thai=Thai;thailand=Thailand;thames=Thames;thanksgiving=Thanksgiving+;thanos=Thanos;theodore=Theodore;theresa=Theresa;theseus=Theseus;thessalonians=Thessalonians;thinkpad=ThinkPad;thomas=Thomas;thompson=Thompson;thomson=Thomson;thor=Thor;thornton=Thornton;thursday=Thursday;thursdays=Thursdays;",
    ["ti"] = ";tibet=Tibet;tibetan=Tibetan;ticktick=TickTick;tidb=TiDB;tiff=TIFF+;tiffany=Tiffany+;tiktok=TikTok;tikv=TiKV;timescaledb=TimescaleDB;timor=Timor;timothy=Timothy+;tina=Tina;tinkertool=TinkerTool;tinypng=TinyPNG;tiobe=TIOBE;titus=Titus;tivo=TiVo;tivoli=Tivoli;",
    ["tm"] = ";tm=TM;tmall=Tmall;",
    ["to"] = ";tobago=Tobago;todd=Todd;todesk=ToDesk;todo=TODO;todoist=Todoist;toefl=TOEFL;togo=Togo;tokelau=Tokelau;tokeninsight=TokenInsight;tokyo=Tokyo;toledo=Toledo;tolkien=Tolkien;toml=TOML;tonga=Tonga;toni=Toni;topeka=Topeka;torah=Torah;torino=Torino;toronto=Toronto;torres=Torres;tory=Tory;totp=TOTP;toulouse=Toulouse;townsend=Townsend;toyota=Toyota;",
    ["tp"] = ";tpu=TPU;",
    ["tr"] = ";tracey=Tracey;tracy=Tracy;tradingview=TradingView;trae=Trae;travelocity=Travelocity;travelodge=Travelodge;travis=Travis;trello=Trello;trent=Trent;trenton=Trenton;trevor=Trevor;tricore=TriCore;trime=Trime;trina=Trina;trinidad=Trinidad;trish=Trish;tristan=Tristan;trojan=Trojan+;troy=Troy;truman=Truman;trump=Trump+;trustpass=TrustPass;",
    ["tt"] = ";tts=TTS;",
    ["tu"] = ";tucson=Tucson;tuesday=Tuesday;tuesdays=Tuesdays;tulsa=Tulsa;tumblr=Tumblr;tunisia=Tunisia;turbopack=Turbopack;turin=Turin;turing=Turing;turismo=Turismo;turkey=Turkey+;turkish=Turkish;turkmenistan=Turkmenistan;tuscany=Tuscany;tuvalu=Tuvalu;",
    ["tv"] = ";tv=TV;tvos=tvOS;",
    ["tw"] = ";tweetbot=Tweetbot;twink=Twink+;twitch=Twitch+;twitter=Twitter+;",
    ["ty"] = ";tyler=Tyler;tyne=Tyne;typeorm=TypeORM;typescript=TypeScript+;typora=Typora;tyson=Tyson;",
    ["ub"] = ";uber=Uber;ubisoft=Ubisoft;ublacklist=uBlacklist;ublock=uBlock;ubuntu=Ubuntu;",
    ["uc"] = ";ucla=UCLA;",
    ["ue"] = ";uefa=UEFA;uefi=UEFI;",
    ["uf"] = ";ufc=UFC;",
    ["ug"] = ";uganda=Uganda;",
    ["ui"] = ";ui=UI;",
    ["uk"] = ";uk=UK;ukraine=Ukraine;ukrainian=Ukrainian;",
    ["ul"] = ";ulaanbaatar=Ulaanbaatar;ultraedit=UltraEdit;ultraman=Ultraman;ulysses=Ulysses;",
    ["un"] = ";un=UN;unclutter=Unclutter;underoath=Underoath;unesco=UNESCO;unicef=UNICEF;unicode=Unicode;unihan=Unihan;uniswap=Uniswap;unity=Unity+;unix=Unix;unocss=UnoCSS;unreal=Unreal+;",
    ["up"] = ";upic=uPic;upnp=UPnP;upscayl=Upscayl;",
    ["ur"] = ";uranus=Uranus;urbana=Urbana;urls=URLs;uruguay=Uruguay;",
    ["us"] = ";us=US+;usdc=USDC;usde=USDe;usds=USDS;usdt=USDT;ussr=USSR;",
    ["ut"] = ";utah=Utah;utools=uTools;",
    ["uu"] = ";uuid=UUID;",
    ["ux"] = ";ux=UX;",
    ["uz"] = ";uzbekistan=Uzbekistan;",
    ["va"] = ";vad=VAD;valencia=Valencia;valentino=Valentino;valerie=Valerie;valhalla=Valhalla;valine=Valine+;valium=Valium;vance=Vance;vancouver=Vancouver;vandal=Vandal+;vandalic=Vandalic;vanderbilt=Vanderbilt;vanessa=Vanessa;vanilla=Vanilla+;vanuatu=Vanuatu;vasp=VASP;vat=VAT+;vatican=Vatican;vaughan=Vaughan;vaughn=Vaughn;vauxhall=Vauxhall;",
    ["ve"] = ";vega=Vega;velcro=Velcro;venetian=Venetian;venezuela=Venezuela;venice=Venice;ventura=Ventura;venus=Venus;vercel=Vercel;verde=Verde;verilog=Verilog;verisign=Verisign;vermont=Vermont;verona=Verona;versace=Versace;versions=Versions+;",
    ["vh"] = ";vhdl=VHDL;",
    ["vi"] = ";viagra=Viagra;vicki=Vicki;vicodin=Vicodin;victoria=Victoria;victorian=Victorian;vida=Vida;vienna=Vienna;viennese=Viennese;viet=Viet;vietnam=Vietnam;vietnamese=Vietnamese;viking=Viking+;vikings=Vikings;vimium=Vimium;viml=VimL;vimr=VimR;vimscript=Vimscript;vince=Vince;vincent=Vincent;vinci=Vinci;vioxx=Vioxx;virginia=Virginia;virginian=Virginian;virgo=Virgo;virtualbox=VirtualBox;visionos=visionOS;vite=Vite+;vitepress=VitePress;vitess=Vitess;vitest=Vitest;vivaldi=Vivaldi;vivian=Vivian;",
    ["vl"] = ";vladimir=Vladimir;vlan=VLAN;vless=VLESS;vlm=VLM;",
    ["vm"] = ";vmess=VMess;vmware=VMware;",
    ["vo"] = ";vodafone=Vodafone;voip=VoIP;volkswagen=Volkswagen+;volte=VoLTE;volvo=Volvo+;vonage=Vonage;vowifi=VoWiFi;",
    ["vr"] = ";vr=VR;vram=VRAM;",
    ["vt"] = ";vtuber=VTuber;",
    ["vu"] = ";vuepress=VuePress;vulkan=Vulkan;vultr=Vultr;",
    ["wa"] = ";wacc=WACC;wagner=Wagner;wakefield=Wakefield;walden=Walden;wales=Wales;waline=Waline;walker=Walker+;walkman=Walkman;wallace=Wallace;wallis=Wallis;walmart=Walmart;walsh=Walsh;walt=Walt;walter=Walter;walters=Walters;waltham=Waltham;walton=Walton;wan=WAN+;wanda=Wanda;wappalyzer=Wappalyzer;warwick=Warwick;warwickshire=Warwickshire;washington=Washington;wasm=WASM,Wasm;wasmedge=WasmEdge;wasmtime=Wasmtime;watchos=watchOS;waterford=Waterford;waterfox=Waterfox;waterloo=Waterloo;watertown=Watertown;watkins=Watkins;watson=Watson;watt=Watt;watts=Watts;waydroid=Waydroid;wayland=Wayland;wayne=Wayne;",
    ["wc"] = ";wc=WC;",
    ["we"] = ";webassembly=WebAssembly;webb=Webb;webcatalog=WebCatalog;webcore=WebCore;webdav=WebDAV;webgl=WebGL;webgpu=WebGPU;webkit=WebKit;weblogic=WebLogic;webm=WebM;webp=WebP;webpack=Webpack+;webrtc=WebRTC;websocket=WebSocket;websphere=WebSphere;webster=Webster;webstorm=WebStorm;wechat=WeChat;wednesday=Wednesday;wednesdays=Wednesdays;weezer=Weezer;weibo=Weibo;wellbutrin=Wellbutrin;wellington=Wellington+;welsh=Welsh+;wendy=Wendy;werkzeug=Werkzeug;werner=Werner;wesley=Wesley;wesleyan=Wesleyan;westchester=Westchester;westfield=Westfield;westin=Westin;westlife=Westlife;westminster=Westminster;weston=Weston;westport=Westport;westwood=Westwood;weymouth=Weymouth;wezterm=WezTerm;",
    ["wh"] = ";whatsapp=WhatsApp;wheaton=Wheaton;white=White+;whitman=Whitman;whitney=Whitney;who=WHO+;",
    ["wi"] = ";wichita=Wichita;wick=Wick+;widevine=Widevine;widget=Widget+;wifi=WiFi;wikimedia=Wikimedia;wikipedia=Wikipedia;wilcox=Wilcox;wiley=Wiley;wilhelm=Wilhelm;wilkes=Wilkes;wilkins=Wilkins;wilkinson=Wilkinson;willard=Willard;william=William;williams=Williams;williamsburg=Williamsburg;williamson=Williamson;willie=Willie;willis=Willis;wilmington=Wilmington;wilson=Wilson;wilton=Wilton;wiltshire=Wiltshire;wimax=WiMAX;wimbledon=Wimbledon;winchester=Winchester;windows=Windows;windsor=Windsor;windsurf=Windsurf+;winget=WinGet;winmerge=WinMerge;winnas=WinNAS;winnie=Winnie;winnipeg=Winnipeg;winscp=WinSCP;winxp=WinXP;wireguard=WireGuard;wireshark=Wireshark;wisconsin=Wisconsin;",
    ["wl"] = ";wlan=WLAN;",
    ["wo"] = ";wolfe=Wolfe;wolfgang=Wolfgang;wolverhampton=Wolverhampton;wondercv=WonderCV;wood=Wood+;woodstock=Woodstock;woodward=Woodward;worcester=Worcester;worcestershire=Worcestershire;word=Word+;wordle=Wordle;wordpress=WordPress;workbuddy=WorkBuddy;workers=Workers+;workflow=Workflow+;workflowy=WorkFlowy;workspace=Workspace+;worldcat=WorldCat;worldcoin=Worldcoin;",
    ["wr"] = ";wright=Wright+;writerside=Writerside;",
    ["wt"] = ";wta=WTA;",
    ["wu"] = ";wunderlist=Wunderlist;",
    ["ww"] = ";wwdc=WWDC;wwii=WWII;wwiii=WWIII;",
    ["wy"] = ";wyatt=Wyatt;wyndham=Wyndham;wyoming=Wyoming;wysiwyg=WYSIWYG;",
    ["xa"] = ";xavier=Xavier;",
    ["xb"] = ";xbox=Xbox;",
    ["xc"] = ";xcode=Xcode;",
    ["xd"] = ";xd=XD;",
    ["xe"] = ";xemacs=XEmacs;xenical=Xenical;xeon=Xeon;xerox=Xerox+;",
    ["xh"] = ";xhtml=XHTML;",
    ["xi"] = ";xiaomi=Xiaomi;",
    ["xm"] = ";xmind=Xmind;",
    ["xn"] = ";xnip=Xnip;",
    ["xp"] = ";xperia=Xperia;",
    ["xr"] = ";xr=XR;",
    ["xs"] = ";xscope=xScope;xshell=Xshell;",
    ["xt"] = ";xtrafinder=XtraFinder;",
    ["ya"] = ";yahoo=Yahoo+;yakima=Yakima;yale=Yale;yamaha=Yamaha;yaml=YAML;yandex=Yandex;yangon=Yangon;yankee=Yankee;yankees=Yankees;yates=Yates;",
    ["ye"] = ";yellowstone=Yellowstone;yemen=Yemen;",
    ["yo"] = ";yokohama=Yokohama;york=York;yorkshire=Yorkshire;yosemite=Yosemite;youdaobot=YoudaoBot;youtube=YouTube;youtuber=YouTuber;",
    ["yu"] = ";yugoslav=Yugoslav;yugoslavia=Yugoslavia;yukon=Yukon;",
    ["za"] = ";zach=Zach;zaire=Zaire;zambia=Zambia;zaraz=Zaraz;",
    ["ze"] = ";zealand=Zealand;zealer=ZEALER;zeiss=Zeiss;zelda=Zelda;zettlr=Zettlr;",
    ["zi"] = ";zimbabwe=Zimbabwe;zion=Zion;zippo=Zippo;",
    ["zk"] = ";zksync=zkSync;",
    ["zo"] = ";zoho=Zoho;zoloft=Zoloft;zookeeper=ZooKeeper+;zoom=Zoom+;zope=Zope;zotero=Zotero;",
    ["zu"] = ";zurich=Zurich;",
    ["zy"] = ";zyban=Zyban;",
})
local function exactForms(raw,ctx,env,segment)
    local spec=surfaceForms[raw]
    if not spec or ctx.input~=raw or ctx.caret_pos~=#raw then return end
    local s=env.engine.schema
    if not s or s.schema_id~="melt_eng" or (s.config:get_int("menu/page_size") or 7)~=7
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_english_completion") then return end
    segment=segment or ctx.composition:back()
    if segment and segment.start==0 and segment._end==#raw and segment:has_tag("abc") then return spec end
end
local function surfaceCandidate(raw,label,kind)
    local c=Candidate(kind,0,#raw,label,"")
    c.preedit=raw
    c.quality=-1000000
    return c
end
-- SPDX-License-Identifier: GPL-3.0-or-later
-- Standalone English only. Generated from one case-sensitive editorial index.
-- No session history here. Keep raw case, user candidates and corrections.
local exactTerms = {}
for label in ("AAB AAC ABB ABC ABCD ABI ABR ABS Accor Acer ACG ACID ACK ACM Acrobat ACT ADC ADHD ADI adidas ADM Adobe ADP ADR ADSL AED Affinity AGI AHK AIDS AIGC AIOps AirAsia Airbnb Airbus AirDrop AirPlay AirPods Airtable AirTag AITO AJAX Akko Alibaba Alienware Alipay Aliyun Alpine Altera Altium Amap Amazon AMD Amex AMOLED Anaconda ANCOVA Anker Anki ANOVA ANSI Ansible ANSYS Anthropic AnyDesk Anytype AORUS AOSP Apache APC APD APFS API APK APNIC Apollo AppImage AppleScript APR APY Aqara Arduino ARM ARP ARR Aruba Asana ASAP ASCII ASEAN ASIC Asics ASML ASMR ASN ASR ASUS ATI ATK Atlassian ATM ATP ATV AUC AUD Audi Audible Audition AUM AUR AURIX Authy AutoCAD AUX Avata AVC AVCHD AVI AVIF AVX AWP AWS Azure Baidu Bandcamp Barclays Baseus Bazel BBC BBQ BBS BDSM Belkin Bentley Benz BERT BEV beyerdynamic BGM BGP BibTeX BIC BigQuery Bilibili BIM Bing BIOS Bitbucket Bitwarden Bixby BlackBerry Blackmagic BlackRock BLE Blender BLEU BLOB Bloomberg Bluesky BMI BMP BMW BOC Boeing BOM Bombardier Booking Bootstrap Bosch Bose BPE BPS Brave Brembo BRL Broadcom Brother BSD BTC BTW BYD ByteDance CAC CAD Caddy Cadence Cadillac CAGR CalDigit CAM Canon Canva CapCut CAPM CarPlay Casio Cassandra Caterpillar Cathay CBA CBD CBR CCD CCTV CDC CDF CDMA CDN CDPR CEF CentOS CEO CER CFA CFD CFO CGI CGPA Chanel ChatGLM ChatGPT Cherry Chery Chevrolet CHF CHRO Chrome Chromium CIA CIFS Cinema CIO CircleCI CISC Citibank Clang Claude CLI ClickHouse ClickUp Clojure Cloudflare CloudFront CloudWatch CMake CMO CMOS CMS CMYK CNAME CNC CNET CNN CNY CockroachDB Codeberg CodePen Codespaces Codex Colab ColorOS Columbia COMAC ComfyUI Compose Composer COMSOL Conda Confluence Continental COO Copilot CORBA CoreML Coros CORS Corsair COSCO Costco COVID CPA CPI CPU CRM Crucial CRUD Crunchyroll CSDN CSRF CSS CSV CTG CTO Ctrip CUDA Cursor CVE CWE DAC Daikin Dart Datadog DAU DaVinci DAW DBA DBMS DBSCAN DCC DCF DCS DCT DDL DDR Debian Decathlon DeepL DeepMind DeepSeek Dell Delta DEM Denon DENZA DevOps DevSecOps DeX DEX DFT DHCP DHL DHTML Dianping Didi Dify DigitalOcean Dimensity DIMM DingTalk Dior DirectX Discord DISM Disney DIY Django DJI DKIM DLC DLL DMARC DMCA DMG DML DNA DNG DNN DNS DNxHD DNxHR Docker DOCX DoH Dolby DOM DoQ DOS DoT Douban Douyin DPI DPO DRAM Dreame DRIP Dropbox DSL DSP Ducati DuckDB DuckDuckGo Duolingo DVB DVD DVI DynamoDB DYOR EasyEDA eBay EBIT EBITDA ECC ECG Eclipse Ecosia ECOVACS EDA Edge EEG EEPROM EFI Elasticsearch ELT Emacs EMBA Embraer EMC Emirates eMMC EMMC EMP EMS EndNote Enscape EPS Epson EPT EPUB EPYC ERP ESA ESG Espressif ETA ETD ETF ETH ETL Etsy Eufy EUR EUV Evernote Excel EXE exFAT EXIF Expedia Exynos Facebook FaceTime Fairbuds Fairlight Fairphone FAQ FastAPI Fastmail FAT FBI Fcitx FDA FDI FEA FedEx Fedora Feedly Feishu FEM Ferrari FFmpeg FFT FHD FIAT FIBA FID Fidelity FIFA FIFO FigJam Figma FiiO FileZilla FIR Firefox Fitbit FLAC Flask Flatpak Fliggy FLOPS Flutter Focusrite FOMC FOMO Ford Fortinet FOSS FPGA FPS Framer Framework FreeBSD Freeform FTIR FTP FTPS FTSE Fujifilm FunASR Funtouch Fusion FWHM FYI GAAP GAN GarageBand Garmin GBA GBC GBP GCC GCSE GDDR GDP GDPR GED Geely GeForce Gemini Gemma Gentoo GFM GFW GIF Gigabyte Gigafactory GIPHY GIS GitBook Gitee GitHub GitLab GLONASS Gmail GMAT GMT GNN GNSS GNU Godot Godox GOG Golang Goodreads GOP GoPro Govee GPA GPIB GPIO GPL GPS GPT GPU Gradle Grafana Grammarly GrapheneOS GraphQL GRE Gree Grok gRPC GRU GST GTA GTM Gucci GUI GUID GVFS Haidilao Haier HandBrake Harman HarmonyOS Haskell Hasselblad HBO HCI HDD HDL HDMI HDR HDRI HDTV HEIC HEIF Helm Heroku HEV HEVC HEYTEA HHD HHKB Hilton Hisense Hitachi HIV HKD HLG HMCL HMI Homebrew HomeKit HomePod Honda Honeywell HONOR Houdini HPE HRM HSBC HSV HSVI HTML HTTP HTTPS HUAWEI HUD Hue Hulu HVAC Hyatt HyperOS HyperX Hyundai IaaS IATA IBAN IBM IBus ICANN ICAO ICC iCloud ICMP ICP ICPC ICQ ICT ICU IDC IDE IdeaPad IDR IEC IEEE IELTS IEPL IETF IFRS IFTTT IGCSE IGMP IGN IID IINA IIoT IKEA Illustrator iMac IMAP IMAX IMBA IME iMessage IMF Immich iMovie IMU InDesign Infineon Infuse Inoreader INR Inspiron Instagram Instapaper Intel IntelliJ IOPS IoT iPad iPadOS IPC IPFS IPLC IPN IPO IPS IPsec IPTV iQIYI IQIYI iQOO IQOS IQR IRQ IRR IRS ISA ISBN ISO ISP ISS ISSN iTunes IVR iWork JBL JDBC JDK Jellyfin Jenkins JetBrains Jira JIT JNI JPEG JPG JPMorgan JPY JRE JRPG JSON JSONL JSP JSX JTAG Julia Jupyter JVM JWT Kafka KaiOS Kardon KaTeX KeePass Kensington Keras Keychron Keyence Keynote KeyShot KFC Kia KIA Kibana KiCad Kindle Kingsoft Kingston KIOXIA Kirin KNN Kobo Komoot KOOK Kotlin KPI KRW KTV Kuaishou Kubernetes KYC LabVIEW Lambda Lamborghini LAN LangChain Lark LastPass LaTeX Latitude Lazada LCD LDAP Leapmotor LED Legion Leica Lenovo Lexus LGBT LGBTQ LGPL LGTM LiDAR LIDAR LIFO Lightroom LineageOS Linear LinkedIn Linksys Linode Linux Llama LlamaIndex LLDB LLM LLVM LMAO LNG Logi Logitech Logseq Logstash Loki LOL LoRA LPG LSP LSTM LTPO LTS LTSC LTV Luckin Lufthansa Lumion Lumix LUT LVDS LVM Lyft Lynk LZW MacBook macOS MAE Maersk MagicOS MagSafe Manjaro MAPPA MariaDB Markdown Marriott Marshall Marvell Mastercard Mastodon Mathematica MathJax MathWorks MATLAB Matplotlib Matroska Matter MAU Maven Mavic Maxon Maya Mazda MBA MBN MBP MBR MCP MCU mDNS MDNS MediaTek Medium Meituan Meizu MEMS Mendeley Meraki Mercedes Mermaid MES Messenger Meta Metal MFA Michelin Micron MicroPython Midea MIDI Midjourney MiHome MikroTik Milvus MIME MindManager Minecraft Miniso MIPI MIPS Miro Mistral MIT Mitsubishi MIUI Mixue Mizuno MJPEG MLB MLOps MLP MoE MOE MoM MongoDB MOQ Morningstar Motorola MOV MPE MPEG MPLS MPV MQTT MRI MRR MSCI MSDN MSE MSI MSN MSVC MTF MTU MTV Muji MVC MVCC MVP MVVM MXN MYR MySQL NAND NAPA NAS NASA NASCAR Nasdaq NASDAQ NAT NATO NAV NBA NBC NCAA NDM Neovim NER NetEase Netflix Netgear Netlify Nextcloud NFC NFL NFS NFT NGFF Nginx NGO NHL NIC Nike Nikon Ninja Nintendo NIO Nissan NixOS NLP NLU NOI Nokia NoSQL Notepad Nothing Notion NPC NPU NPV NSFW NTFS NTP NTR Nubia NUMA Numbers NumPy NuPhy Nuxt NVENC NVIDIA NVMe NVME NYC NYSE NYU NZD OAuth OBS Obsidian OCR OCSP Octane ODBC ODE ODM OECD OEM Ogg OGG OKR OKX OLAP OLED Ollama OLS OLTP Olympus Omega OMG OmniFocus Omron OneDrive OneNote OnePlus Onkyo ONNX OOP OpenAI OpenAPI OpenBSD OpenCC OpenCL OpenCV OpenEXR OpenGL OpenID OpenJDK OpenResty OpenRouter OpenShift OpenSSH OpenSSL openSUSE OpenTelemetry OpenVINO OpenWrt Opera OPPO OptiPlex Opus OriginOS ORM Osmo OSPF OSS OTC Outlook Overleaf ownCloud OxygenOS PaaS PAC Packer Panasonic Pandas Pandoc Patagonia PayPal PCA PCB PCDN PCE PCI PCIe PCM PCMCIA PCR PDE PDF Pentax Perl Perplexity pfSense PHEV Philips PhotoPrism Photoshop PHP PID Pinduoduo Pinterest Pinyin Pirelli Pixelmator PlantUML PlatformIO PlayStation PLC Plex PMI PNG POCO Podman Polar POP Porsche POS POSIX PostgreSQL Postman PowerPoint PowerShell PPI PPPoE PPT Prada Precision Premiere ProArt Procreate Prometheus ProRAW ProRes Protobuf ProtonMail Proxmox PSNR PSP PTAL PTFE PUA PUBG Puma PuTTY PVC PVE PVP PyCharm PyPI PyTorch Qantas QLED QLoRA QMK QNAP QoQ Quadro Qualcomm Quark QUIC QuickSync QuickTime Quizlet Qunar Qwen QWERT RabbitMQ Radeon RAG RAID Railway RAM Rapoo Razer RBAC RDBMS RDMA React realme Reddit Redis REDMI Redshift Redux REIT Replit REST RESTful Reuters Revit RFC RFID RFT RGB RHEL Rhino Ricoh Rider Rime RION RISC RLHF RMB RMS RMSE RNA RNN ROA Roblox Roborock ROC RocketMQ ROCm Rode ROE ROG ROI Roland Rolex ROM Ronin RoPE ROS RPA RPC RPG RPM RSS RTK RTOS RTP RTSP Ruby Rust RustDesk Ryanair Ryzen SaaS Safari Sailfish Salesforce Salomon SAML Samsung Samyang SAN SanDisk SAP SAR SARS SAS SAT SATA Satechi SCADA Scala Scarlett Schneider SciPy SCM SDDM SDK SDRAM Seaborn Seagate SEC SEGGER Seiko SEM Sennheiser Sentry SEO SEPA ServiceNow SFC SFT SFTP SFX SGD SharePoint Sharp SHEIN Sherpa Shopee Shopify Shure Sidecar Siemens Sigma Signal SIM SIMD Simulink SIP Siri Skechers Sketch SketchUp SKU Skype Slack SmallRig SmartTag SmartThings SMB SMS SMTP Snapchat Snapdragon SNMP Snowflake SNR SoC SOCKS SOHO SolidWorks Sonoff Sonos Sony SOP SOS SoundCloud SourceForge SPA SPF Splunk Spotify SPSS SQL SQLite Squarespace SRAM SRT SSD SSH SSID SSIM SSL SSO Starbucks Stata Steam SteamOS SteelSeries STEM Strava Stripe Subaru Substack Supermicro Surface Suunto SUV Suzuki Svelte SVG SVGZ SVM SVN Swagger SWIFT SwiftUI Switch SWOT Syncthing Synology Synopsys Tableau Tailscale Tailwind Tamron Taobao TCL TCP Teams TeamViewer TED Telegram Temu Tencent TensorFlow TensorRT Terraform TerraMaster Tesla Tesseract TestFlight THB ThinkBook ThinkPad Threadripper Threads Thunderbird THX TickTick TIFF TikTok TIOBE TLS Tmall TNT TOC TODO Todoist TOEFL TOML Toshiba TOTP Toyota TPM TPU Trello Trime Tripadvisor TrueNAS TSMC TSNE TSV TSX TTS TUI Tuya TVA tvOS TWD Twitch Twitter TypeScript Typst Uber Ubiquiti Ubisoft Ubuntu UCLA UDP UEFA UEFI UFC UFO UFS UGREEN UID UML UNESCO UNICEF Unicode UniFi UnionPay Uniqlo Unisoc Unity UNO Unraid Unreal UPnP UPS URI URL USA USB USD USDC USDS USDT USPS USSR UTC UTF UUID UVA UVB UWB VAD VAE Vagrant Vanguard Varmilo VASP VAT VBR VCD VCR VCS VDI VeraCrypt Vercel VESA VFS VFX VGA VHD VHDL VHDX Vim VinFast VIP VirtualBox Visa Visio visionOS Vite Vivaldi vivo Vivobook VLAN VLESS vLLM VLM VMM VMware VNC VND VNIC VOD VoIP VOIP Volkswagen Volvo Vorbis VOX VPC VPLS VPN VPS VPU VPX VRAM VRF VRRP VST VTT Vue Vulkan Vultr VVC VXLAN WACC Walmart WAN Wanxiang WASM watchOS WAV Wayland WearOS Weasel Weaviate WebAssembly Webex Webflow WebGL WebGPU WebKit WebM WEBM WebP WEBP Webpack WebSocket WebStorm WeChat WeCom Weibo Weixin WER WhatsApp Whisper WHO WiFi Wikipedia Windsurf WinForms WinRAR WinSCP WinUI WinZip WIPO WireGuard WLAN WMS WMV Wolfram WooCommerce Wooting WordPress Workday WPS WSL WTA WTF WTI WTO Wuling WWDC WWI WWII WWIII xAI XAML Xbox Xcode Xerox XHTML Xiaohongshu Xiaomi Xilinx XLR XLS XLSX XMind XML Xorg Xpeng XSLT XSS XXL Yahoo Yamaha YAML Yaskawa Yeelight Yoga Youku YouTube YoY YUV Zara ZBrush ZEALER Zed ZEEKR Zeiss Zenbook Zenfone Zephyrus ZeroTier Zhihu Zhiyun Zigbee ZMK Zoom Zotero Zwift ZZZ"):gmatch("%S+") do
    local id=label:lower()
    local forms=exactTerms[id] or {}
    forms[#forms+1]=label
    exactTerms[id]=forms
end
local function activeTerms(raw,ctx,env,segment)
    local set=exactTerms[raw]
    if not set or ctx.input~=raw or ctx.caret_pos~=#raw then return end
    local s=env.engine.schema
    if not s or (s.schema_id~="melt_eng" and s.schema_id~="wanxiang_english")
        or (s.config:get_int("menu/page_size") or 7)~=7
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_english_completion") then return end
    segment=segment or ctx.composition:back()
    if segment and segment.start==0 and segment._end==#raw and segment:has_tag("abc") then return set end
end

-- A split sentence or completion must be traceable to the typed letters.
-- Each token consumes at least one letter. Ignore punctuation only inside
-- the native split; this does not turn an arbitrary prefix into a command.
local function splitTerm(c,raw)
    if not c or c.start~=0 or c._end~=#raw then return false end
    local g=c:get_genuine()
    if not g or g.start~=0 or g._end~=#raw or g.type~=c.type
        or (c.type~="sentence" and c.type~="completion" and c.type~="fallback") then return false end
    if not c.text:match("^[a-zA-Z][a-zA-Z.+%-]* [a-zA-Z][a-zA-Z.+ -]*$") then return false end
    local glued=c.text:lower():gsub(" ","")
    if g.text~=c.text and g.text:lower()~=glued then return false end
    if glued==raw then return true end
    local offsets={[0]=true}
    for token in c.text:lower():gmatch("[^ ]+") do
        local spans={}
        for pos in pairs(offsets) do
            for i=1,math.min(#token,#raw-pos) do
                if raw:byte(pos+i)~=token:byte(i) then break end
                spans[pos+i]=true
            end
        end
        if not next(spans) then return false end
        offsets=spans
    end
    return offsets[#raw]==true
end

local function offerTerms(raw,set,out)
    local page,added={},{}
    local function protected(c)
        local g=c:get_genuine()
        return not g or not g.type or c.type:match("^user") or g.type:match("^user")
    end
    local function complete(c)
        return c.start==0 and c._end==#raw
    end
    local function create(label)
        added[label]=true
        return surfaceCandidate(raw,label,"suishen_form")
    end
    local function amend()
        if #page==0 then
            for _,label in ipairs(set) do page[#page+1]=create(label) end
            if not added[raw] then page[#page+1]=surfaceCandidate(raw,raw,"suishen_literal") end
            return
        end
        local seen={}
        for _,c in ipairs(page) do
            if protected(c) then return end
            if complete(c) then seen[c.text]=true end
        end
        -- Retain an exact head (including lower-case homographs), or a
        -- spelling correction. Promote only over an automatic split.
        local prefer=splitTerm(page[1],raw)
        for _,label in ipairs(set) do
            if seen[label] and prefer then
                for i,c in ipairs(page) do
                    if complete(c) and c.text==label then
                        table.insert(page,1,table.remove(page,i))
                        break
                    end
                end
            elseif not seen[label] then
                -- Reserve one visible slot. Never evict an exact case variant.
                local at=math.min(#page+1,7)
                while at>1 and page[at] and page[at].text:lower()==raw do at=at-1 end
                if at>1 then
                    if page[7] and at<7 then local displaced=table.remove(page,at); page[#page+1]=displaced end
                    table.insert(page,prefer and 1 or math.min(7,#page+1),create(label))
                end
            end
            prefer=false
        end
    end
    local function flush()
        amend()
        for _,v in ipairs(page) do out(v) end
        page=nil
    end
    return function(c)
        if not page then
            if c and (not added[c.text] or not complete(c) or protected(c)) then out(c) end
        elseif not c then flush()
        else
            page[#page+1]=c
            if #page==7 then flush() end
        end
    end
end

-- SPDX-License-Identifier: GPL-3.0-or-later
-- Default preserves the entire page. Opt-in affects at most slot seven,
-- leaving Space and the first six candidates intact.
local prefixWords={}
for raw,label in ("acco=Accor acro=Acrobat acrob=Acrobat acroba=Acrobat adid=adidas adida=adidas adob=Adobe affin=Affinity affini=Affinity affinit=Affinity aiop=AIOps aira=AirAsia airas=AirAsia airasi=AirAsia airbn=Airbnb airbu=Airbus aird=AirDrop airdr=AirDrop airdro=AirDrop airpl=AirPlay airpla=AirPlay airpo=AirPods airpod=AirPods airtab=Airtable airtabl=Airtable alib=Alibaba aliba=Alibaba alibab=Alibaba alienw=Alienware alienwa=Alienware alienwar=Alienware alip=Alipay alipa=Alipay aliy=Aliyun aliyu=Aliyun alpi=Alpine alpin=Alpine alte=Altera alti=Altium altiu=Altium amaz=Amazon amazo=Amazon amol=AMOLED amole=AMOLED anaco=Anaconda anacon=Anaconda anacond=Anaconda anco=ANCOVA ancov=ANCOVA anke=Anker anov=ANOVA ansib=Ansible ansibl=Ansible ansy=ANSYS anthro=Anthropic anthrop=Anthropic anthropi=Anthropic anyd=AnyDesk anyde=AnyDesk anydes=AnyDesk anyt=Anytype anyty=Anytype anytyp=Anytype aoru=AORUS apac=Apache apach=Apache apni=APNIC apol=Apollo apoll=Apollo appim=AppImage appima=AppImage appimag=AppImage applescr=AppleScript applescri=AppleScript applescrip=AppleScript aqar=Aqara ardu=Arduino ardui=Arduino arduin=Arduino arub=Aruba asan=Asana asci=ASCII asea=ASEAN atlass=Atlassian atlassi=Atlassian atlassia=Atlassian audib=Audible audibl=Audible auditi=Audition auditio=Audition auri=AURIX autoc=AutoCAD autoca=AutoCAD avat=Avata avch=AVCHD azur=Azure baid=Baidu bandc=Bandcamp bandca=Bandcamp bandcam=Bandcamp barcl=Barclays barcla=Barclays barclay=Barclays baseu=Baseus baze=Bazel belk=Belkin belki=Belkin bentl=Bentley bentle=Bentley beyerdyna=beyerdynamic beyerdynam=beyerdynamic beyerdynami=beyerdynamic bibt=BibTeX bibte=BibTeX bigqu=BigQuery bigque=BigQuery bigquer=BigQuery bilib=Bilibili bilibi=Bilibili bilibil=Bilibili bitbuc=Bitbucket bitbuck=Bitbucket bitbucke=Bitbucket bitwar=Bitwarden bitward=Bitwarden bitwarde=Bitwarden bixb=Bixby blackbe=BlackBerry blackber=BlackBerry blackberr=BlackBerry blackma=Blackmagic blackmag=Blackmagic blackmagi=Blackmagic blackr=BlackRock blackro=BlackRock blackroc=BlackRock blen=Blender blende=Blender bloomb=Bloomberg bloombe=Bloomberg bloomber=Bloomberg bluesk=Bluesky boei=Boeing boein=Boeing bombardi=Bombardier bombardie=Bombardier booki=Booking bookin=Booking bootst=Bootstrap bootstr=Bootstrap bootstra=Bootstrap bosc=Bosch brav=Brave brem=Brembo bremb=Brembo broadc=Broadcom broadco=Broadcom brot=Brother brothe=Brother byteda=ByteDance bytedan=ByteDance bytedanc=ByteDance cadd=Caddy cade=Cadence caden=Cadence cadenc=Cadence cadil=Cadillac cadill=Cadillac cadilla=Cadillac caldi=CalDigit caldig=CalDigit caldigi=CalDigit cano=Canon canv=Canva capc=CapCut capcu=CapCut carpl=CarPlay carpla=CarPlay casi=Casio cassan=Cassandra cassand=Cassandra cassandr=Cassandra caterpil=Caterpillar caterpill=Caterpillar caterpilla=Caterpillar cath=Cathay catha=Cathay cento=CentOS chane=Chanel chatgl=ChatGLM chatgp=ChatGPT cherr=Cherry chevro=Chevrolet chevrol=Chevrolet chevrole=Chevrolet chromi=Chromium chromiu=Chromium cine=Cinema cinem=Cinema circl=CircleCI circlec=CircleCI citib=Citibank citiba=Citibank citiban=Citibank clau=Claude claud=Claude clickho=ClickHouse clickhou=ClickHouse clickhous=ClickHouse clicku=ClickUp cloj=Clojure cloju=Clojure clojur=Clojure cloudfl=Cloudflare cloudfla=Cloudflare cloudflar=Cloudflare cloudfr=CloudFront cloudfro=CloudFront cloudfron=CloudFront cloudwa=CloudWatch cloudwat=CloudWatch cloudwatc=CloudWatch cmak=CMake cnam=CNAME cockroac=CockroachDB cockroachd=CockroachDB codeb=Codeberg codebe=Codeberg codeber=Codeberg codep=CodePen codepe=CodePen codespa=Codespaces codespac=Codespaces colo=ColorOS coloro=ColorOS colum=Columbia columb=Columbia columbi=Columbia comf=ComfyUI comfyu=ComfyUI coms=COMSOL comso=COMSOL cond=Conda conflue=Confluence confluen=Confluence confluenc=Confluence continen=Continental continenta=Continental copi=Copilot copil=Copilot copilo=Copilot corb=CORBA corem=CoreML coro=Coros corsa=Corsair corsai=Corsair cosc=COSCO costc=Costco covi=COVID cruc=Crucial cruci=Crucial crucia=Crucial crunchyr=Crunchyroll crunchyro=Crunchyroll crunchyrol=Crunchyroll ctri=Ctrip curs=Cursor curso=Cursor daik=Daikin daiki=Daikin datad=Datadog datado=Datadog davi=DaVinci davin=DaVinci davinc=DaVinci dbsc=DBSCAN dbsca=DBSCAN debi=Debian debia=Debian decath=Decathlon decathl=Decathlon decathlo=Decathlon deepm=DeepMind deepmi=DeepMind deepmin=DeepMind deeps=DeepSeek deepse=DeepSeek deepsee=DeepSeek delt=Delta deno=Denon denz=DENZA devo=DevOps devop=DevOps devsec=DevSecOps devseco=DevSecOps devsecop=DevSecOps dhtm=DHTML dianp=Dianping dianpi=Dianping dianpin=Dianping digitaloc=DigitalOcean digitaloce=DigitalOcean digitalocea=DigitalOcean dimens=Dimensity dimensi=Dimensity dimensit=Dimensity dingt=DingTalk dingta=DingTalk dingtal=DingTalk direc=DirectX discor=Discord disn=Disney disne=Disney djan=Django djang=Django dmar=DMARC docke=Docker dolb=Dolby doub=Douban douba=Douban douy=Douyin douyi=Douyin drea=Dreame dropb=Dropbox dropbo=Dropbox duca=Ducati duckduc=DuckDuckGo duckduck=DuckDuckGo duckduckg=DuckDuckGo duoli=Duolingo duolin=Duolingo duoling=Duolingo dynam=DynamoDB dynamod=DynamoDB easye=EasyEDA easyed=EasyEDA ebitd=EBITDA ecli=Eclipse eclip=Eclipse eclips=Eclipse ecos=Ecosia ecosi=Ecosia ecov=ECOVACS ecova=ECOVACS ecovac=ECOVACS eepr=EEPROM eepro=EEPROM elasticsea=Elasticsearch elasticsear=Elasticsearch elasticsearc=Elasticsearch emac=Emacs embr=Embraer embra=Embraer embrae=Embraer emira=Emirates emirat=Emirates endn=EndNote endno=EndNote endnot=EndNote ensc=Enscape ensca=Enscape enscap=Enscape epso=Epson espres=Espressif espress=Espressif espressi=Espressif evern=Evernote everno=Evernote evernot=Evernote exce=Excel exfa=exFAT expe=Expedia exped=Expedia expedi=Expedia exyn=Exynos exyno=Exynos faceb=Facebook facebo=Facebook faceboo=Facebook faceti=FaceTime facetim=FaceTime fairb=Fairbuds fairbu=Fairbuds fairbud=Fairbuds fairli=Fairlight fairlig=Fairlight fairligh=Fairlight fairph=Fairphone fairpho=Fairphone fairphon=Fairphone fasta=FastAPI fastap=FastAPI fastm=Fastmail fastma=Fastmail fastmai=Fastmail fcit=Fcitx fede=FedEx fedo=Fedora fedor=Fedora feedl=Feedly feis=Feishu feish=Feishu ferr=Ferrari ferra=Ferrari ferrar=Ferrari ffmp=FFmpeg ffmpe=FFmpeg fidel=Fidelity fideli=Fidelity fidelit=Fidelity figj=FigJam figja=FigJam figm=Figma filezi=FileZilla filezil=FileZilla filezill=FileZilla firef=Firefox firefo=Firefox fitb=Fitbit fitbi=Fitbit flas=Flask flatp=Flatpak flatpa=Flatpak flig=Fliggy fligg=Fliggy flut=Flutter flutt=Flutter flutte=Flutter focusr=Focusrite focusri=Focusrite focusrit=Focusrite forti=Fortinet fortin=Fortinet fortine=Fortinet framew=Framework framewo=Framework framewor=Framework freeb=FreeBSD freebs=FreeBSD freef=Freeform freefo=Freeform freefor=Freeform fujif=Fujifilm fujifi=Fujifilm fujifil=Fujifilm funa=FunASR funas=FunASR funto=Funtouch funtou=Funtouch funtouc=Funtouch fusi=Fusion fusio=Fusion garageb=GarageBand garageba=GarageBand garageban=GarageBand garm=Garmin garmi=Garmin geel=Geely gefo=GeForce gefor=GeForce geforc=GeForce gemi=Gemini gemin=Gemini gemm=Gemma gent=Gentoo gento=Gentoo gigab=Gigabyte gigaby=Gigabyte gigabyt=Gigabyte gigafact=Gigafactory gigafacto=Gigafactory gigafactor=Gigafactory giph=GIPHY gitb=GitBook gitbo=GitBook gitboo=GitBook gite=Gitee gith=GitHub githu=GitHub gitl=GitLab gitla=GitLab glon=GLONASS glona=GLONASS glonas=GLONASS gmai=Gmail gola=Golang golan=Golang goodre=Goodreads goodrea=Goodreads goodread=Goodreads gopr=GoPro gove=Govee gradl=Gradle graf=Grafana grafa=Grafana grafan=Grafana gramma=Grammarly grammarl=Grammarly graphen=GrapheneOS graphene=GrapheneOS grapheneo=GrapheneOS graphq=GraphQL gucc=Gucci haidi=Haidilao haidil=Haidilao haidila=Haidilao haie=Haier handbr=HandBrake handbra=HandBrake handbrak=HandBrake harma=Harman harmon=HarmonyOS harmonyo=HarmonyOS hask=Haskell haske=Haskell haskel=Haskell hasselb=Hasselblad hasselbl=Hasselblad hasselbla=Hasselblad herok=Heroku heyt=HEYTEA heyte=HEYTEA hilt=Hilton hilto=Hilton hise=Hisense hisen=Hisense hisens=Hisense hita=Hitachi hitac=Hitachi hitach=Hitachi homeb=Homebrew homebr=Homebrew homebre=Homebrew homek=HomeKit homeki=HomeKit homep=HomePod homepo=HomePod hond=Honda honeyw=Honeywell honeywe=Honeywell honeywel=Honeywell houd=Houdini houdi=Houdini houdin=Houdini huaw=HUAWEI huawe=HUAWEI hyat=Hyatt hypero=HyperOS hyun=Hyundai hyund=Hyundai hyunda=Hyundai ican=ICANN iclo=iCloud iclou=iCloud ideap=IdeaPad ideapa=IdeaPad ielt=IELTS iftt=IFTTT igcs=IGCSE illustra=Illustrator illustrat=Illustrator illustrato=Illustrator imess=iMessage imessa=iMessage imessag=iMessage immi=Immich immic=Immich imov=iMovie imovi=iMovie indes=InDesign indesi=InDesign indesig=InDesign infin=Infineon infine=Infineon infineo=Infineon infu=Infuse infus=Infuse inorea=Inoreader inoread=Inoreader inoreade=Inoreader inspi=Inspiron inspir=Inspiron inspiro=Inspiron instag=Instagram instagr=Instagram instagra=Instagram instapa=Instapaper instapap=Instapaper instapape=Instapaper intell=IntelliJ intelli=IntelliJ ipado=iPadOS ipse=IPsec itun=iTunes itune=iTunes iwor=iWork jellyf=Jellyfin jellyfi=Jellyfin jenk=Jenkins jenki=Jenkins jenkin=Jenkins jetbra=JetBrains jetbrai=JetBrains jetbrain=JetBrains jpmor=JPMorgan jpmorg=JPMorgan jpmorga=JPMorgan juli=Julia jupy=Jupyter jupyt=Jupyter jupyte=Jupyter kafk=Kafka kaio=KaiOS kard=Kardon kardo=Kardon keepa=KeePass keepas=KeePass kensing=Kensington kensingt=Kensington kensingto=Kensington kera=Keras keych=Keychron keychr=Keychron keychro=Keychron keye=Keyence keyen=Keyence keyenc=Keyence keyn=Keynote keyno=Keynote keynot=Keynote keysh=KeyShot keysho=KeyShot kiba=Kibana kiban=Kibana kica=KiCad kindl=Kindle kingso=Kingsoft kingsof=Kingsoft kingst=Kingston kingsto=Kingston kiox=KIOXIA kioxi=KIOXIA kiri=Kirin komo=Komoot komoo=Komoot kotl=Kotlin kotli=Kotlin kuais=Kuaishou kuaish=Kuaishou kuaisho=Kuaishou kuberne=Kubernetes kubernet=Kubernetes kubernete=Kubernetes labv=LabVIEW labvi=LabVIEW labvie=LabVIEW lambd=Lambda lamborgh=Lamborghini lamborghi=Lamborghini lamborghin=Lamborghini langch=LangChain langcha=LangChain langchai=LangChain lastp=LastPass lastpa=LastPass lastpas=LastPass latit=Latitude latitu=Latitude latitud=Latitude laza=Lazada lazad=Lazada leapmo=Leapmotor leapmot=Leapmotor leapmoto=Leapmotor legi=Legion legio=Legion leic=Leica leno=Lenovo lenov=Lenovo lexu=Lexus lightr=Lightroom lightro=Lightroom lightroo=Lightroom lineag=LineageOS lineageo=LineageOS linke=LinkedIn linkedi=LinkedIn linksy=Linksys lino=Linode linod=Linode linu=Linux llamain=LlamaIndex llamaind=LlamaIndex llamainde=LlamaIndex logit=Logitech logite=Logitech logitec=Logitech logse=Logseq logst=Logstash logsta=Logstash logstas=Logstash lucki=Luckin luftha=Lufthansa lufthan=Lufthansa lufthans=Lufthansa lumio=Lumion macb=MacBook macbo=MacBook macboo=MacBook maco=macOS maer=Maersk maers=Maersk magi=MagicOS magico=MagicOS mags=MagSafe magsa=MagSafe magsaf=MagSafe manj=Manjaro manja=Manjaro manjar=Manjaro mapp=MAPPA mari=MariaDB mariad=MariaDB markd=Markdown markdo=Markdown markdow=Markdown marri=Marriott marrio=Marriott marriot=Marriott marsha=Marshall marv=Marvell marve=Marvell masterc=Mastercard masterca=Mastercard mastercar=Mastercard masto=Mastodon mastod=Mastodon mastodo=Mastodon mathemat=Mathematica mathemati=Mathematica mathematic=Mathematica mathj=MathJax mathja=MathJax mathwo=MathWorks mathwor=MathWorks mathwork=MathWorks matl=MATLAB matla=MATLAB matplot=Matplotlib matplotl=Matplotlib matplotli=Matplotlib matro=Matroska matros=Matroska matrosk=Matroska mave=Maven mavi=Mavic maxo=Maxon mazd=Mazda mediat=MediaTek mediu=Medium meit=Meituan meitu=Meituan meitua=Meituan meiz=Meizu mende=Mendeley mendel=Mendeley mendele=Mendeley mera=Meraki merak=Meraki merce=Mercedes merced=Mercedes mercede=Mercedes merm=Mermaid merma=Mermaid mermai=Mermaid messen=Messenger messeng=Messenger messenge=Messenger miche=Michelin micheli=Michelin micropyt=MicroPython micropyth=MicroPython micropytho=MicroPython mide=Midea midjour=Midjourney midjourn=Midjourney midjourne=Midjourney miho=MiHome mihom=MiHome mikro=MikroTik mikrot=MikroTik mikroti=MikroTik milv=Milvus milvu=Milvus mindmana=MindManager mindmanag=MindManager mindmanage=MindManager minecr=Minecraft minecra=Minecraft minecraf=Minecraft minis=Miniso mistr=Mistral mistra=Mistral mitsubi=Mitsubishi mitsubis=Mitsubishi mitsubish=Mitsubishi mixu=Mixue mizu=Mizuno mizun=Mizuno mjpe=MJPEG mlop=MLOps mong=MongoDB mongo=MongoDB mongod=MongoDB morningst=Morningstar morningsta=Morningstar motoro=Motorola motorol=Motorola mysq=MySQL nasc=NASCAR nasca=NASCAR neov=Neovim neovi=Neovim nete=NetEase netea=NetEase neteas=NetEase netf=Netflix netfl=Netflix netfli=Netflix netg=Netgear netge=Netgear netgea=Netgear netl=Netlify netli=Netlify netlif=Netlify nextcl=Nextcloud nextclo=Nextcloud nextclou=Nextcloud ngin=Nginx niko=Nikon ninj=Ninja ninte=Nintendo ninten=Nintendo nintend=Nintendo niss=Nissan nissa=Nissan nixo=NixOS noki=Nokia nosq=NoSQL notep=Notepad notepa=Notepad noth=Nothing nothi=Nothing nothin=Nothing noti=Notion notio=Notion nubi=Nubia numbe=Numbers nump=NumPy nuph=NuPhy nven=NVENC nvid=NVIDIA nvidi=NVIDIA oaut=OAuth obsid=Obsidian obsidi=Obsidian obsidia=Obsidian octa=Octane octan=Octane olla=Ollama ollam=Ollama olym=Olympus olymp=Olympus olympu=Olympus omeg=Omega omnifo=OmniFocus omnifoc=OmniFocus omnifocu=OmniFocus omro=Omron onedr=OneDrive onedri=OneDrive onedriv=OneDrive onen=OneNote oneno=OneNote onenot=OneNote onep=OnePlus onepl=OnePlus oneplu=OnePlus onky=Onkyo openap=OpenAPI openb=OpenBSD openbs=OpenBSD opene=OpenEXR openex=OpenEXR openg=OpenGL openi=OpenID openj=OpenJDK openjd=OpenJDK openre=OpenResty openres=OpenResty openrest=OpenResty openrou=OpenRouter openrout=OpenRouter openroute=OpenRouter opensh=OpenShift openshi=OpenShift openshif=OpenShift opensu=openSUSE opensus=openSUSE openteleme=OpenTelemetry opentelemet=OpenTelemetry opentelemetr=OpenTelemetry openv=OpenVINO openvi=OpenVINO openvin=OpenVINO openw=OpenWrt openwr=OpenWrt oper=Opera optip=OptiPlex optipl=OptiPlex optiple=OptiPlex origi=OriginOS origino=OriginOS outl=Outlook outlo=Outlook outloo=Outlook overl=Overleaf overle=Overleaf overlea=Overleaf owncl=ownCloud ownclo=ownCloud ownclou=ownCloud oxyge=OxygenOS oxygeno=OxygenOS packe=Packer panaso=Panasonic panason=Panasonic panasoni=Panasonic pando=Pandoc patago=Patagonia patagon=Patagonia patagoni=Patagonia payp=PayPal paypa=PayPal pcmc=PCMCIA pcmci=PCMCIA pent=Pentax penta=Pentax perplexi=Perplexity perplexit=Perplexity pfse=pfSense pfsen=pfSense pfsens=pfSense phili=Philips photopr=PhotoPrism photopri=PhotoPrism photopris=PhotoPrism photosh=Photoshop photosho=Photoshop pinduo=Pinduoduo pinduod=Pinduoduo pinduodu=Pinduoduo pinter=Pinterest pintere=Pinterest pinteres=Pinterest piny=Pinyin pinyi=Pinyin pire=Pirelli pirel=Pirelli pirell=Pirelli pixelma=Pixelmator pixelmat=Pixelmator pixelmato=Pixelmator plantu=PlantUML plantum=PlantUML platfor=PlatformIO platformi=PlatformIO playstat=PlayStation playstati=PlayStation playstatio=PlayStation podm=Podman podma=Podman pola=Polar pors=Porsche porsc=Porsche porsch=Porsche posi=POSIX postgre=PostgreSQL postgresq=PostgreSQL postm=Postman postma=Postman powerpo=PowerPoint powerpoi=PowerPoint powerpoin=PowerPoint powersh=PowerShell powershe=PowerShell powershel=PowerShell pppo=PPPoE prad=Prada precisi=Precision precisio=Precision premi=Premiere premie=Premiere proa=ProArt proar=ProArt procre=Procreate procrea=Procreate procreat=Procreate prometh=Prometheus promethe=Prometheus prometheu=Prometheus prora=ProRAW prore=ProRes protob=Protobuf protobu=Protobuf protonm=ProtonMail protonma=ProtonMail protonmai=ProtonMail prox=Proxmox proxm=Proxmox proxmo=Proxmox putt=PuTTY pych=PyCharm pycha=PyCharm pychar=PyCharm pyto=PyTorch pytor=PyTorch pytorc=PyTorch qant=Qantas qanta=Qantas qlor=QLoRA quadr=Quadro qualc=Qualcomm qualco=Qualcomm qualcom=Qualcomm quar=Quark quicks=QuickSync quicksy=QuickSync quicksyn=QuickSync quickt=QuickTime quickti=QuickTime quicktim=QuickTime quizl=Quizlet quizle=Quizlet quna=Qunar qwer=QWERT rabbitm=RabbitMQ rade=Radeon radeo=Radeon railw=Railway railwa=Railway rapo=Rapoo raze=Razer rdbm=RDBMS reac=React redd=Reddit reddi=Reddit redi=Redis redm=REDMI redsh=Redshift redshi=Redshift redshif=Redshift redu=Redux repl=Replit repli=Replit restf=RESTful restfu=RESTful reut=Reuters reute=Reuters reuter=Reuters revi=Revit rhin=Rhino rico=Ricoh robl=Roblox roblo=Roblox robor=Roborock roboro=Roborock roboroc=Roborock rocke=RocketMQ rocketm=RocketMQ rola=Roland rolan=Roland roni=Ronin rustd=RustDesk rustde=RustDesk rustdes=RustDesk ryana=Ryanair ryanai=Ryanair ryze=Ryzen safa=Safari safar=Safari sailf=Sailfish sailfi=Sailfish sailfis=Sailfish salesfo=Salesforce salesfor=Salesforce salesforc=Salesforce salo=Salomon salom=Salomon salomo=Salomon sams=Samsung samsu=Samsung samsun=Samsung samy=Samyang samya=Samyang samyan=Samyang sandi=SanDisk sandis=SanDisk sate=Satechi satec=Satechi satech=Satechi scad=SCADA scal=Scala scarl=Scarlett scarle=Scarlett schnei=Schneider schneid=Schneider schneide=Schneider scip=SciPy sdra=SDRAM seab=Seaborn seabo=Seaborn seabor=Seaborn seag=Seagate seaga=Seagate seagat=Seagate segg=SEGGER segge=SEGGER seik=Seiko sennhei=Sennheiser sennheis=Sennheiser sennheise=Sennheiser sentr=Sentry servicen=ServiceNow serviceno=ServiceNow sharepo=SharePoint sharepoi=SharePoint sharepoin=SharePoint shei=SHEIN sher=Sherpa sherp=Sherpa shope=Shopee shopi=Shopify shopif=Shopify shur=Shure sidec=Sidecar sideca=Sidecar siem=Siemens sieme=Siemens siemen=Siemens sigm=Sigma signa=Signal simul=Simulink simuli=Simulink simulin=Simulink skech=Skechers skeche=Skechers skecher=Skechers sketchu=SketchUp skyp=Skype slac=Slack smallr=SmallRig smallri=SmallRig smartta=SmartTag smartthi=SmartThings smartthin=SmartThings smartthing=SmartThings snapc=Snapchat snapch=Snapchat snapcha=Snapchat snapdra=Snapdragon snapdrag=Snapdragon snapdrago=Snapdragon snowfl=Snowflake snowfla=Snowflake snowflak=Snowflake solidwo=SolidWorks solidwor=SolidWorks solidwork=SolidWorks sonof=Sonoff soundcl=SoundCloud soundclo=SoundCloud soundclou=SoundCloud sourcefo=SourceForge sourcefor=SourceForge sourceforg=SourceForge splu=Splunk splun=Splunk spoti=Spotify spotif=Spotify sqli=SQLite sqlit=SQLite squaresp=Squarespace squarespa=Squarespace squarespac=Squarespace starbu=Starbucks starbuc=Starbucks starbuck=Starbucks steamo=SteamOS steelser=SteelSeries steelseri=SteelSeries steelserie=SteelSeries stra=Strava strav=Strava stri=Stripe suba=Subaru subar=Subaru subst=Substack substa=Substack substac=Substack supermi=Supermicro supermic=Supermicro supermicr=Supermicro surfa=Surface surfac=Surface suun=Suunto suunt=Suunto suzu=Suzuki suzuk=Suzuki svel=Svelte svelt=Svelte swagg=Swagger swagge=Swagger swiftu=SwiftUI swit=Switch switc=Switch syncth=Syncthing syncthi=Syncthing syncthin=Syncthing synol=Synology synolo=Synology synolog=Synology synop=Synopsys synops=Synopsys synopsy=Synopsys tabl=Tableau tablea=Tableau tailsc=Tailscale tailsca=Tailscale tailscal=Tailscale tailw=Tailwind tailwi=Tailwind tailwin=Tailwind tamr=Tamron tamro=Tamron taob=Taobao taoba=Taobao teamvie=TeamViewer teamview=TeamViewer teamviewe=TeamViewer teleg=Telegram telegr=Telegram telegra=Telegram tenc=Tencent tence=Tencent tencen=Tencent tensorf=TensorFlow tensorfl=TensorFlow tensorflo=TensorFlow tensorr=TensorRT terraf=Terraform terrafo=Terraform terrafor=Terraform terramas=TerraMaster terramast=TerraMaster terramaste=TerraMaster tesl=Tesla tesser=Tesseract tessera=Tesseract tesserac=Tesseract testfli=TestFlight testflig=TestFlight testfligh=TestFlight thinkb=ThinkBook thinkbo=ThinkBook thinkboo=ThinkBook thinkp=ThinkPad thinkpa=ThinkPad threadrip=Threadripper threadripp=Threadripper threadrippe=Threadripper thunderb=Thunderbird thunderbi=Thunderbird thunderbir=Thunderbird tickt=TickTick tickti=TickTick ticktic=TickTick tikt=TikTok tikto=TikTok tiob=TIOBE tmal=Tmall todoi=Todoist todois=Todoist toef=TOEFL tosh=Toshiba toshi=Toshiba toshib=Toshiba toyo=Toyota toyot=Toyota trel=Trello trell=Trello tripadvi=Tripadvisor tripadvis=Tripadvisor tripadviso=Tripadvisor truen=TrueNAS truena=TrueNAS twitc=Twitch twitt=Twitter twitte=Twitter typescr=TypeScript typescri=TypeScript typescrip=TypeScript typs=Typst ubiqu=Ubiquiti ubiqui=Ubiquiti ubiquit=Ubiquiti ubis=Ubisoft ubiso=Ubisoft ubisof=Ubisoft ubun=Ubuntu ubunt=Ubuntu ugre=UGREEN ugree=UGREEN unes=UNESCO unesc=UNESCO unice=UNICEF unico=Unicode unicod=Unicode unif=UniFi unionp=UnionPay unionpa=UnionPay uniq=Uniqlo uniql=Uniqlo unis=Unisoc uniso=Unisoc unra=Unraid unrai=Unraid unre=Unreal unrea=Unreal vagr=Vagrant vagra=Vagrant vagran=Vagrant vangu=Vanguard vangua=Vanguard vanguar=Vanguard varm=Varmilo varmi=Varmilo varmil=Varmilo veracr=VeraCrypt veracry=VeraCrypt veracryp=VeraCrypt verc=Vercel verce=Vercel vinf=VinFast vinfa=VinFast vinfas=VinFast virtualb=VirtualBox virtualbo=VirtualBox visiono=visionOS vival=Vivaldi vivald=Vivaldi vivob=Vivobook vivobo=Vivobook vivoboo=Vivobook vles=VLESS vmwa=VMware vmwar=VMware volkswa=Volkswagen volkswag=Volkswagen volkswage=Volkswagen volv=Volvo vorb=Vorbis vorbi=Vorbis vulk=Vulkan vulka=Vulkan vult=Vultr vxla=VXLAN walm=Walmart walma=Walmart walmar=Walmart wanxi=Wanxiang wanxia=Wanxiang wanxian=Wanxiang watc=watchOS watcho=watchOS wayl=Wayland wayla=Wayland waylan=Wayland wearo=WearOS weas=Weasel wease=Weasel weavi=Weaviate weavia=Weaviate weaviat=Weaviate webassem=WebAssembly webassemb=WebAssembly webassembl=WebAssembly webe=Webex webf=Webflow webfl=Webflow webflo=Webflow webgp=WebGPU webk=WebKit webki=WebKit webpa=Webpack webpac=Webpack websoc=WebSocket websock=WebSocket websocke=WebSocket webst=WebStorm websto=WebStorm webstor=WebStorm wech=WeChat wecha=WeChat weco=WeCom weib=Weibo weix=Weixin weixi=Weixin whats=WhatsApp whatsa=WhatsApp whatsap=WhatsApp whis=Whisper whisp=Whisper whispe=Whisper wikipe=Wikipedia wikiped=Wikipedia wikipedi=Wikipedia windsu=Windsurf windsur=Windsurf winfo=WinForms winfor=WinForms winform=WinForms winr=WinRAR winra=WinRAR winsc=WinSCP winu=WinUI winz=WinZip winzi=WinZip wiregu=WireGuard wiregua=WireGuard wireguar=WireGuard wolfr=Wolfram wolfra=Wolfram woocomme=WooCommerce woocommer=WooCommerce woocommerc=WooCommerce woot=Wooting wooti=Wooting wootin=Wooting wordpr=WordPress wordpre=WordPress wordpres=WordPress workd=Workday workda=Workday wuli=Wuling wulin=Wuling xcod=Xcode xero=Xerox xhtm=XHTML xiaohong=Xiaohongshu xiaohongs=Xiaohongshu xiaohongsh=Xiaohongshu xiaom=Xiaomi xili=Xilinx xilin=Xilinx xmin=XMind xpen=Xpeng yaho=Yahoo yama=Yamaha yamah=Yamaha yask=Yaskawa yaska=Yaskawa yaskaw=Yaskawa yeeli=Yeelight yeelig=Yeelight yeeligh=Yeelight youk=Youku yout=YouTube youtu=YouTube youtub=YouTube zbru=ZBrush zbrus=ZBrush zeale=ZEALER zeek=ZEEKR zeis=Zeiss zenb=Zenbook zenbo=Zenbook zenboo=Zenbook zenf=Zenfone zenfo=Zenfone zenfon=Zenfone zephy=Zephyrus zephyru=Zephyrus zerot=ZeroTier zeroti=ZeroTier zerotie=ZeroTier zhih=Zhihu zhiy=Zhiyun zhiyu=Zhiyun zigb=Zigbee zigbe=Zigbee zote=Zotero zoter=Zotero zwif=Zwift"):gmatch("([a-z]+)=([a-zA-Z]+)") do
    prefixWords[raw]=label
end
-- Extra spellings are opt-in. Pack the one to four missing letters as bits.
local brandPrefixes, contested, brandForms = {}, {}, {}
for label,mask in ("ASRock3 AUTOFIT3 AUTOPRIMOF Abaqus3 AlipayHK1 Android7 Angular7 Anthropic8 AppleCare7 AudioengineF Autodesk7 BAIXING7 BAUKING7 BIGMOTOR7 BeiDou3 Binance7 Bitwarden8 Blizzard7 Bluetooth7 Burberry7 ByteDance8 CATIA1 Capcom1 CarrefourF Cartier3 Cassandra8 Changan1 Chevrolet8 ChromaDB3 ChromeOS1 Chromecast7 ClickHouse8 CloudWatch8 CockroachDB8 CoffeeScriptF Coinbase7 Confluence8 Continental8 CorelDRAW7 Cortex3 DAZHANG7 DOUTOR3 DROPTOP3 DUOFUJIAOF DataGrip7 Decathlon8 Delphi3 DevSecOps8 DevTools7 DigitalOcean8 DirectDraw7 DirectML1 DisplayPort7 DuckDuckGo8 Dyson1 ECMAScriptF ETECSA3 Elasticsearch8 Elixir3 Erlang3 Espressif8 Ethernet3 Express7 FAISS1 FITINN3 Fairlight8 Fairphone8 Finder1 Firebase7 Firestore7 Flickr2 Fortnite7 Fortran3 FreeCAD3 Galaxy1 Galileo7 Genesis1 Gigafactory8 Goodreads8 Google3 GrabFood7 GulfstreamF HEIWADO7 HOPCOMS7 HYDROTOUR7 Hadoop3 HarmonyOS8 Hasselblad8 Hershey3 ImageNet3 Infiniti1 InfluxDB7 Inkscape7 Instapaper8 JIAJIAYUEF JOYFIT3 Jaguar3 JavaScriptF JetBrains8 KCOFFEE7 KOKORO3 KOMERI3 Kensington8 Keychain3 Klipsch7 Krita1 Kubernetes8 LEGOLAND7 Lamborghini8 LangChain8 Laravel3 Lexar1 LlamaIndex8 Lufthansa8 LululemonF MEGALOS3 MPreis3 ManfrottoF Maple1 Marantz3 Mathematica8 Matplotlib8 Messenger8 MicroLED3 Microsoft7 Midjourney8 MindManager8 Mitsubishi8 Moonshot3 Multisim3 NEXTAGE2 NavIC1 NespressoF NetBSD3 Nextcloud8 Noctua3 NuGet1 OmniFocus8 OpenMP1 OpenRouter8 OpenSearchB OpenStack7 OpenTelemetry8 OpenVPN1 OpenXR1 OriginLab3 PARKROYALF Parcel3 Pascal3 Patagonia8 Pepsi1 Perplexity8 Peugeot7 Phanteks7 PhotoPrism8 Pinduoduo8 Pinecone7 Pioneer7 Pixelmator8 Polaroid3 Polestar3 PostgreSQL8 PowerPoint8 PowerToys7 ProMotion7 Procreate8 Prolog3 Prometheus8 Proteus3 Python3 Quartus1 QuillBot3 RADAR1 RAKBANK7 Reebok3 Renault7 ResNet3 Resolve7 Rivian3 RoBERTa2 Rockchip7 Rollup1 SLAWEX3 SONAR1 STARCAR3 SUREMOOV7 Schneider8 Seasonic5 Sennheiser8 SentencePieceF SharePoint8 Sheraton7 Snapdragon8 Soundcore3 SourceForge8 Spark1 SpotlightF Supabase7 Supermicro8 Swatch1 Syncthing8 Technics7 Tecno1 Tesseract8 TestFlight8 Threadripper8 Thule1 Thunderbolt3 Timberland7 Tomcat3 TradingView7 Transcend7 TransformersA Tripadvisor8 Tumblr3 VELOLEO7 VeraCrypt8 Vivado1 Volkswagen8 WebRTC3 WebSocket8 Westone2 Whirlpool7 WhisperKit3 Windows2 WireGuard8 WordPress8 Wyndham7 Zhipu1 beyerdynamic8 cuDNN1 iPhone3"):gmatch("([A-Za-z]+)([1-9A-F])") do
    local flags=tonumber(mask,16)
    local key=label:lower()
    if not exactTerms[key] and not prefixWords[key] then brandForms[key]=label end
    for missing=1,4 do
        if flags%2==1 then brandPrefixes[label:sub(1,-1-missing):lower()]=label end
        flags=math.floor(flags/2)
    end
end
for key in ("alip alipa capc direc infin keych openv origi pola quar sher thunderb whis whisp whispe"):gmatch("[a-z]+") do contested[key]=true end
local function safeSeventh(c,g,raw)
    -- Only a full-span, non-literal, non-personal public suggestion can move.
    return c.start==0 and c._end==#raw and g.start==0 and g._end==#raw
        and c.text and g.text and c.text~="" and g.text~=""
        and c.text:lower()~=raw and g.text:lower()~=raw
        and not c.type:find("spell") and not g.type:find("spell")
        and not c.type:find("correct") and not g.type:find("correct")
end
local function activePrefix(raw,ctx,env,segment)
    local label=prefixWords[raw]
    if not label and brandPrefixes[raw] and ctx:get_option("suishen_brand_slot") then
        label=brandPrefixes[raw]
    end
    if not label and brandForms[raw] and ctx:get_option("suishen_brand_slot") then
        label=brandForms[raw]
    end
    if not label or exactTerms[raw] or #raw<4 or #label<#raw or (#label==#raw and brandForms[raw]~=label) or #label-#raw>4 or (#label-#raw==4 and #raw<5)
        or label:sub(1,#raw):lower()~=raw or ctx.input~=raw or ctx.caret_pos~=#raw then return end
    local s=env.engine.schema
    if not s or s.schema_id~="melt_eng"
        or (s.config:get_int("menu/page_size") or 7)~=7
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_english_completion") then return end
    local seg=segment or ctx.composition:back()
    if seg and seg.start==0 and seg._end==#raw and seg:has_tag("abc") then return label end
end
local function offerPrefix(raw,label,out,enabled)
    local count,blocked,inserted=0,false,false
    local reserve=enabled and not contested[raw]
    return function(c)
        if c then
            count=count+1
            if inserted and c.text==label then
                local duplicate=c:get_genuine()
                if duplicate and duplicate.type and c.type and not duplicate.type:match("^user")
                    and not c.type:match("^user") and duplicate.text==label then return end
            end
            if not blocked then
                local g=c:get_genuine()
                blocked=not g or not c.type or not g.type
                    or c.type:match("^user") or g.type:match("^user")
                    or c.text==label or g.text==label
                if count==7 and not blocked and reserve and safeSeventh(c,g,raw) then
                    inserted=true
                    out(surfaceCandidate(raw,label,"suishen_completion"))
                end
                blocked=blocked or count>=7
            end
            out(c)
        elseif not blocked and count==0 then
            -- The editor previously committed the unfinished word on Space.
            -- Keep that spelling first. Only a tap can choose the extension.
            blocked=true
            out(surfaceCandidate(raw,raw,"suishen_literal"))
            out(surfaceCandidate(raw,label,"suishen_completion"))
        elseif not blocked and count>0 and count<7 then
            blocked=true
            out(surfaceCandidate(raw,label,"suishen_completion"))
        end
    end
end

local function surfacePage(raw,spec,out)
    local top,seen,added={},{},{}
    local protected,literal=false,false
    local function protect(c)
        local g=c:get_genuine()
        return not g or not g.type or c.type:match("^user") or g.type:match("^user")
    end
    local function offer(text,kind)
        added[text]=true
        return surfaceCandidate(raw,text,kind)
    end
    local function flush()
        local n=#top
        if not protected then
            local missing={}
            for _,word in ipairs(spec) do
                if not seen[word] then missing[#missing+1]=word end
            end
            if #missing>0 then
                -- Keep the head of a genuine word and never replace a
                -- correction with a brand. A longer completion is optional.
                local a=top[1]
                local prefix=a and #a.text>#raw and a.text:sub(1,#raw):lower()==raw
                local split=a and a.text:find(" ",1,true) and a.text:gsub(" ",""):lower()==raw
                local prefer=not a or (not literal and not spec.lower and #spec==1
                    and (prefix or split) and a.text==a.text:lower() and a.type~="suishen_spelling")
                local pos=prefer and 1 or 2
                -- If an exact variant already lies at the edge, keep it
                -- visible and move only a longer completion off the page.
                for i=1,#missing do
                    local item=offer(missing[i],"suishen_form")
                    table.insert(top,pos,item)
                    pos=pos+1
                end
                for j=8,#top do
                    if top[j].text:lower()==raw then
                        for k=7,pos,-1 do
                            if top[k].text:lower()~=raw then
                                -- Move only the non-literal. Two new spellings
                                -- can put the existing literal as far back as 9.
                                top[k],top[j]=top[j],top[k]
                                break
                            end
                        end
                    end
                end
                if n==0 then table.insert(top,1,offer(raw,"suishen_literal")) end
            end
        end
        for _,v in ipairs(top) do out(v) end
        top=nil
    end
    return function(c)
        if not top then
            if c and (not added[c.text] or protect(c) or c.start~=0 or c._end~=#raw) then out(c) end
        elseif not c then flush()
        else
            if protect(c) then protected=true end
            if c.text:lower()==raw then literal=true end
            top[#top+1]=c
            seen[c.text]=true
            if #top==7 then flush() end
        end
    end
end

local triplet_codes = {
    ["abc"]={"ABC","abc"},
    ["abs"]={"ABS"},
    ["acg"]={"ACG"},
    ["ack"]={"ACK"},
    ["acm"]={"ACM"},
    ["ada"]={"Ada"},
    ["adc"]={"ADC"},
    ["adm"]={"ADM"},
    ["agi"]={"AGI"},
    ["ahk"]={"AHK"},
    ["ali"]={"Ali"},
    ["amd"]={"AMD"},
    ["amy"]={"Amy"},
    ["ann"]={"Ann"},
    ["apc"]={"APC"},
    ["api"]={"API"},
    ["apk"]={"APK"},
    ["arm"]={"ARM","arm"},
    ["asn"]={"ASN"},
    ["ati"]={"ATI"},
    ["atk"]={"ATK"},
    ["atm"]={"ATM"},
    ["atv"]={"ATV"},
    ["aud"]={"AUD"},
    ["aur"]={"AUR"},
    ["aux"]={"AUX"},
    ["avi"]={"AVI"},
    ["awp"]={"AWP"},
    ["aws"]={"AWS"},
    ["bbc"]={"BBC"},
    ["bbq"]={"BBQ"},
    ["bbs"]={"BBS"},
    ["bgm"]={"BGM"},
    ["bmp"]={"BMP"},
    ["bmw"]={"BMW"},
    ["bob"]={"Bob"},
    ["boc"]={"BOC"},
    ["bsd"]={"BSD"},
    ["btc"]={"BTC"},
    ["btw"]={"BTW"},
    ["cba"]={"CBA"},
    ["cbd"]={"CBD"},
    ["ccd"]={"CCD"},
    ["cdc"]={"CDC"},
    ["cdn"]={"CDN"},
    ["cef"]={"CEF"},
    ["ceo"]={"CEO"},
    ["cfo"]={"CFO"},
    ["cgi"]={"CGI"},
    ["cia"]={"CIA"},
    ["cio"]={"CIO"},
    ["cli"]={"CLI"},
    ["cms"]={"CMS"},
    ["cnn"]={"CNN"},
    ["coo"]={"COO"},
    ["cox"]={"Cox","cox"},
    ["cpu"]={"CPU"},
    ["css"]={"CSS"},
    ["cto"]={"CTO"},
    ["cve"]={"CVE"},
    ["cwe"]={"CWE"},
    ["del"]={"Del","del"},
    ["diy"]={"DIY"},
    ["dlc"]={"DLC"},
    ["dll"]={"DLL"},
    ["dna"]={"DNA"},
    ["dnd"]={"DnD"},
    ["dns"]={"DNS"},
    ["doh"]={"DoH"},
    ["dom"]={"DOM","dom"},
    ["doq"]={"DoQ"},
    ["dos"]={"DOS","DoS"},
    ["dpi"]={"DPI"},
    ["dsl"]={"DSL"},
    ["dvd"]={"DVD"},
    ["efi"]={"EFI"},
    ["emp"]={"EMP"},
    ["ems"]={"EMS"},
    ["esc"]={"Esc"},
    ["eth"]={"ETH"},
    ["eur"]={"EUR"},
    ["eva"]={"Eva"},
    ["faq"]={"FAQ"},
    ["fbi"]={"FBI"},
    ["fda"]={"FDA"},
    ["fhd"]={"FHD"},
    ["fps"]={"FPS"},
    ["ftp"]={"FTP"},
    ["fyi"]={"FYI"},
    ["gba"]={"GBA"},
    ["gbc"]={"GBC"},
    ["gbp"]={"GBP"},
    ["gcc"]={"GCC"},
    ["gdp"]={"GDP"},
    ["ged"]={"GED"},
    ["gfm"]={"GFM"},
    ["gfw"]={"GFW"},
    ["ghz"]={"GHz"},
    ["gif"]={"GIF"},
    ["gil"]={"Gil"},
    ["gis"]={"GIS"},
    ["gmt"]={"GMT"},
    ["gnu"]={"GNU","gnu"},
    ["gpl"]={"GPL","gpl"},
    ["gps"]={"GPS"},
    ["gpt"]={"GPT"},
    ["gpu"]={"GPU"},
    ["gta"]={"GTA"},
    ["gui"]={"GUI"},
    ["gus"]={"Gus"},
    ["han"]={"Han"},
    ["hbo"]={"HBO"},
    ["hdd"]={"HDD"},
    ["hdl"]={"HDL"},
    ["hhd"]={"HHD"},
    ["hiv"]={"HIV"},
    ["hud"]={"HUD"},
    ["ian"]={"Ian"},
    ["ibm"]={"IBM"},
    ["icp"]={"ICP"},
    ["icq"]={"ICQ"},
    ["ict"]={"ICT"},
    ["icu"]={"ICU"},
    ["idc"]={"IDC"},
    ["ide"]={"IDE"},
    ["ign"]={"IGN"},
    ["ime"]={"IME"},
    ["imf"]={"IMF"},
    ["ios"]={"iOS"},
    ["ipc"]={"IPC"},
    ["ipn"]={"IPN"},
    ["ipo"]={"IPO"},
    ["irs"]={"IRS"},
    ["iso"]={"ISO"},
    ["isp"]={"ISP"},
    ["jay"]={"Jay","jay"},
    ["jdk"]={"JDK"},
    ["jew"]={"Jew"},
    ["jim"]={"Jim"},
    ["joe"]={"Joe"},
    ["jon"]={"Jon"},
    ["jpg"]={"JPG"},
    ["jre"]={"JRE"},
    ["jsp"]={"JSP"},
    ["jvm"]={"JVM"},
    ["kfc"]={"KFC"},
    ["kia"]={"KIA"},
    ["kim"]={"Kim"},
    ["kpi"]={"KPI"},
    ["ktv"]={"KTV"},
    ["lan"]={"LAN"},
    ["lcd"]={"LCD"},
    ["led"]={"LED","led"},
    ["leo"]={"Leo"},
    ["liz"]={"Liz"},
    ["llm"]={"LLM"},
    ["lol"]={"LOL"},
    ["lsp"]={"LSP"},
    ["lts"]={"LTS"},
    ["lua"]={"Lua"},
    ["mac"]={"Mac"},
    ["mag"]={"Mag"},
    ["may"]={"May","may"},
    ["mba"]={"MBA"},
    ["mbn"]={"MBN"},
    ["mbp"]={"MBP"},
    ["mbr"]={"MBR"},
    ["mcp"]={"MCP"},
    ["mcu"]={"MCU"},
    ["mit"]={"MIT"},
    ["mri"]={"MRI"},
    ["msn"]={"MSN"},
    ["mtv"]={"MTV"},
    ["mvc"]={"MVC"},
    ["mvp"]={"MVP"},
    ["nas"]={"NAS"},
    ["nba"]={"NBA"},
    ["nbc"]={"NBC"},
    ["ndm"]={"NDM"},
    ["nfc"]={"NFC"},
    ["nft"]={"NFT"},
    ["ngo"]={"NGO"},
    ["nlp"]={"NLP"},
    ["npc"]={"NPC"},
    ["ntr"]={"NTR"},
    ["nyc"]={"NYC"},
    ["ocr"]={"OCR"},
    ["okx"]={"OKX"},
    ["omg"]={"OMG"},
    ["oop"]={"OOP"},
    ["opt"]={"Opt"},
    ["ora"]={"Ora"},
    ["orm"]={"ORM"},
    ["oss"]={"OSS"},
    ["otc"]={"OTC"},
    ["oxc"]={"Oxc"},
    ["pac"]={"PAC"},
    ["pci"]={"PCI"},
    ["pdf"]={"PDF"},
    ["phd"]={"PhD"},
    ["php"]={"PHP"},
    ["png"]={"PNG"},
    ["poe"]={"Poe"},
    ["pos"]={"POS"},
    ["ppt"]={"PPT"},
    ["psp"]={"PSP"},
    ["pua"]={"PUA"},
    ["pvc"]={"PVC"},
    ["pve"]={"PVE"},
    ["pvp"]={"PVP"},
    ["qos"]={"QoS"},
    ["ram"]={"RAM","ram"},
    ["rex"]={"Rex"},
    ["rfc"]={"RFC"},
    ["rft"]={"RFT"},
    ["rgb"]={"RGB"},
    ["rna"]={"RNA"},
    ["rom"]={"ROM","rom"},
    ["roy"]={"Roy"},
    ["rpg"]={"RPG"},
    ["rss"]={"RSS"},
    ["sam"]={"Sam"},
    ["sdk"]={"SDK"},
    ["seo"]={"SEO"},
    ["sfc"]={"SFC"},
    ["sim"]={"SIM"},
    ["sir"]={"Sir","sir"},
    ["sms"]={"SMS"},
    ["sos"]={"SOS"},
    ["spa"]={"SPA","spa"},
    ["sql"]={"SQL"},
    ["ssd"]={"SSD"},
    ["ssh"]={"SSH","ssh"},
    ["ssl"]={"SSL"},
    ["suv"]={"SUV"},
    ["svg"]={"SVG"},
    ["svn"]={"SVN"},
    ["tai"]={"Tai"},
    ["tcl"]={"TCL"},
    ["tcp"]={"TCP"},
    ["ted"]={"TED","ted"},
    ["tel"]={"Tel"},
    ["tim"]={"Tim"},
    ["tls"]={"TLS"},
    ["tnt"]={"TNT"},
    ["toc"]={"TOC"},
    ["tpm"]={"TPM"},
    ["udp"]={"UDP"},
    ["ufo"]={"UFO"},
    ["uid"]={"UID"},
    ["uml"]={"UML"},
    ["uno"]={"UNO","Uno"},
    ["ups"]={"UPS"},
    ["uri"]={"URI"},
    ["url"]={"URL"},
    ["usa"]={"USA"},
    ["usb"]={"USB"},
    ["usd"]={"USD"},
    ["utc"]={"UTC"},
    ["utf"]={"UTF"},
    ["vcd"]={"VCD"},
    ["vcr"]={"VCR"},
    ["vcs"]={"VCS"},
    ["vga"]={"VGA"},
    ["vim"]={"Vim"},
    ["vip"]={"VIP"},
    ["vpn"]={"VPN"},
    ["vps"]={"VPS"},
    ["vue"]={"Vue"},
    ["wav"]={"WAV"},
    ["wii"]={"Wii"},
    ["wmv"]={"WMV"},
    ["wps"]={"WPS"},
    ["wsl"]={"WSL"},
    ["wtf"]={"WTF"},
    ["wto"]={"WTO"},
    ["wwi"]={"WWI"},
    ["xee"]={"Xee"},
    ["xml"]={"XML"},
    ["xxl"]={"XXL"},
    ["zoe"]={"Zoe"},
    ["zsh"]={"Zsh"},
    ["zzz"]={"ZZZ"},
}
local function short_form(raw, segment, env)
    if #raw~=3 or not segment or segment.start~=0 or segment._end~=3 then return end
    local labels=triplet_codes[raw]
    if not labels then return end
    local ctx=env.engine.context
    local s=env.engine.schema
    if not s or s.schema_id~="melt_eng" or (s.config:get_int("menu/page_size") or 7)~=7
        or ctx.input~=raw or ctx.caret_pos~=3 or not segment:has_tag("abc")
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_english_completion") then return end
    return labels
end
local function initial_candidate(word,raw,kind)
    local c=Candidate(kind,0,3,word,"")
    c.preedit=raw
    c.quality=-1000000
    return c
end
local function initials_page(input,raw,labels)
    local top,seen={},{}
    local distinct=#labels==1
    local protected=false
    local function emit()
        local has_literal=seen[raw]
        -- A learned item or an existing exact spelling keeps its place.
        -- A shared code such as arm/ARM always retains the lowercase head.
        local can_lead=not protected and distinct and not has_literal and not seen[labels[1]]
        if can_lead then
            yield(initial_candidate(labels[1],raw,"suishen_case"))
            seen[labels[1]]=true
        end
        -- An exact lowercase head may already occupy a whole page with its
        -- continuations. Keep the head and the relative order of all originals.
        if not distinct and not protected and top[1] and top[1].text==raw and #top==7 then
            for _,label in ipairs(labels) do
                if not seen[label] then
                    table.insert(top,2,initial_candidate(label,raw,"suishen_case"))
                    seen[label]=true
                end
            end
        end
        for i=1,#top do yield(top[i]) end
        if not protected then
            if #top==0 and not seen[raw] then
                yield(initial_candidate(raw,raw,"suishen_literal"))
                seen[raw]=true
            end
            for _,label in ipairs(labels) do
                if not seen[label] then
                    yield(initial_candidate(label,raw,"suishen_case"))
                    seen[label]=true
                end
            end
        end
        top=nil
    end
    for c in input:iter() do
        if c.type~="suishen_case_seed" then
            if top then
                local g=c:get_genuine()
                if not g or c.type:match("^user") or g.type:match("^user") then protected=true end
                top[#top+1]=c
                seen[c.text]=true
                if #top==7 then emit() end
            else yield(c) end
        end
    end
    if top then emit() end
end

function M.init(env)
    env.more = Component.Translator(env.engine, "", "table_translator@suishen_more")
end

    -- BEGIN empty spelling bridge
local function spellingSeed(raw,ctx,env,segment)
        if #raw<5 or #raw>17 then return false end
        if #raw>=6 and raw:match("^[a-z]+$")
            and require("suishen_alternatives").opens(raw,ctx,env.engine.schema,segment) then return true end
        return require("suishen_press").open(raw,ctx,env,segment)
    end
    -- END empty spelling bridge
function M.func(raw, segment, env)
    local ctx = env.engine.context
    if exactForms(raw,ctx,env,segment) then
        yield(surfaceCandidate(raw,raw,"suishen_form_seed"))
    elseif (not triplet_codes[raw] and activeTerms(raw,ctx,env,segment))
        or spellingSeed(raw,ctx,env,segment)
        or activePrefix(raw,ctx,env,segment) then
        -- Keep an empty translation open without taking the typed spelling
        -- away from native results, corrections or lowercase homographs.
        -- appendOriginal consumes this marker before any visible output.
        yield(surfaceCandidate(raw,"","suishen_form_seed"))
    end
    if #raw==3 then
        local labels=short_form(raw,segment,env)
        if labels then yield(initial_candidate(labels[1],raw,"suishen_case_seed")) end
        return
    end
    if not env.more or #raw < 4 or not raw:match("^[A-Za-z][a-z]+$")
        or segment.start ~= 0 or segment._end ~= #raw or ctx.caret_pos ~= #raw
        or ctx:get_option("ascii_mode") or not segment:has_tag("abc") then return end
    local code = raw:lower()
    local off = ctx:get_option("_suishen_disable_english_completion")
    local function offer()
        local c=require("suishen_word_heads").emptyWord(raw,segment,env)
        if c then yield(c) end
    end
    local tr = env.more:query(code, segment)
    if not tr then return offer() end
    local n = 0
    for candidate in tr:iter() do
        local folded = candidate.text:lower()
        if folded:sub(1, #raw) == code and candidate._end == #raw then
            if off and folded ~= code then return end
            local label = candidate.text
            if raw:match("^[A-Z]") then label = raw:sub(1, 1) .. label:sub(2) end
            local extra = ShadowCandidate(candidate, "suishen_more", label, "")
            extra.quality = -100
            yield(extra)
            n = n + 1
            if n == 10 then return end
        end
    end
    if n==0 then offer() end
end

local function learned(cand)
    local kind = cand:get_genuine().type
    return kind == "user_table" or kind == "user_phrase" or kind == "user_entry"
end

-- Preserve partial commands except for a repeated public label that already
-- has a whole-input correction. Never discard the learned form of a word.
local function appendOriginal(input, env, send)
    local ctx = env.engine.context
    local raw = ctx.input
    if #raw==3 and triplet_codes[raw] then
        local labels=short_form(raw,ctx.composition:back(),env)
        if labels then return initials_page(input,raw,labels) end
    end
    if #raw < 4 or not raw:match("^[A-Za-z][a-z]+$") then
        for cand in input:iter() do if cand.type~="suishen_form_seed" then send(cand) end end
        return
    end
    local extras, complete, pending = {}, {}, {}
    local correction
    local count = 0
    local checking = #raw >= 5 and #raw <= 18
    local folded = raw:lower()
    local function finish()
        checking = false
        -- Fill slot seven with an exact spelling only if it would otherwise
        -- be below the first seven. Do not promote a mere prefix completion.
        if #pending > 0 then
            for _, extra in ipairs(extras) do
                if extra.text:lower() == folded and not complete[extra.text] then
                    complete[extra.text] = true
                    send(extra)
                    break
                end
            end
            for _, cand in ipairs(pending) do send(cand) end
            pending = {}
        end
    end
    local function flush()
        for _, extra in ipairs(extras) do
            if not complete[extra.text] then
                complete[extra.text] = true
                send(extra)
            end
        end
        extras = {}
    end
    -- Keep the provisional spelling only when the original stream was empty.
    local empty,other=nil,false
    for cand in input:iter() do
        if cand.type~="suishen_empty_head" and cand.type~="suishen_form_seed" then other=true end
        if cand.type=="suishen_form_seed" then
            -- Only opens the menu for otherwise empty input.
        elseif cand.type=="suishen_empty_head" then
            empty=cand
        elseif cand.type == "suishen_more" then
            extras[#extras + 1] = cand
            if checking and #pending > 0 then finish() end
        elseif correction == cand.text and cand.start == 0 and not learned(cand) then
            -- A synthetic correction already commits this exact visible text.
        elseif cand.start == 0 and cand._end == #raw then
            if cand.type == "suishen_spelling" then correction = cand.text end
            count = count + 1
            complete[cand.text] = true
            if checking and count >= 7 then
                if learned(cand) or cand.text:lower() == folded then
                    -- Leave any learned item or existing exact match in its slot.
                    checking = false
                    for _, item in ipairs(pending) do send(item) end
                    pending = {}
                    send(cand)
                else
                    pending[#pending + 1] = cand
                    if #extras > 0 or #pending == 26 then finish() end
                end
            else
                send(cand)
            end
        else
            finish()
            if count > 0 and #extras > 0 then flush() end
            send(cand)
            count = count + 1
        end
    end
    finish()
    flush()
    if empty and not other then send(empty) end
end

function M.append(input,env)
    local ctx=env.engine.context
    local raw=ctx.input
    if not exactForms(raw,ctx,env) and not activeTerms(raw,ctx,env)
        and not spellingSeed(raw,ctx,env)
        and not activePrefix(raw,ctx,env) then return appendOriginal(input,env,yield) end
    local emitted=false
    appendOriginal(input,env,function(c)
        emitted=true
        yield(c)
    end)
    if not emitted then
        -- The next public filters check visible text before emitting a word.
        -- Keep this stage neutral too, including on an empty translation.
        local label=exactForms(raw,ctx,env) and raw or ""
        yield(surfaceCandidate(raw,label,"suishen_form_seed"))
    end
end

-- The discovery and word-head filters can already supply one or more
-- spellings on an otherwise empty page. Always let them finish first.
-- BEGIN explicit dictionary tap
-- The dictionary may stop a letter before the end while showing a complete
-- word. Only widen a visible, non-leading word for an extra final key.
-- This is also needed when corrections are off. No new word is offered.
local function explicitEndTap(raw,ctx,schema,send)
    local n=#raw
    if n<3 or n>40 or raw:byte(-1)~=raw:byte(-2)
        or not raw:match("^[a-zA-Z]+$") or not schema or schema.schema_id~="melt_eng"
        or ctx.input~=raw or ctx.caret_pos~=n or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_lexicon") then return end
    local seg=ctx.composition:back()
    if not seg or seg.start~=0 or seg._end~=n or not seg:has_tag("abc") then return end
    local stem=raw:sub(1,-2):lower()
    local width=schema.config:get_int("menu/page_size") or 7
    local pos=0
    return function(c)
        pos=pos+1
        if pos>1 and pos<=width and c.start==0 and c._end==n-1
            and c.text:lower()==stem and not c.type:match("^user") then
            local g=c:get_genuine()
            if g and g.start==0 and g._end==n-1 and g.text==c.text
                and (g.type=="table" or g.type=="phrase" or g.type=="completion" or g.type=="idiom") then
                local word=Candidate("suishen_tap_spelling",0,n,c.text,c.comment)
                word.preedit=raw
                send(word)
                return
            end
        end
        send(c)
    end
end
-- END explicit dictionary tap
function M.surface(input,env)
    local ctx=env.engine.context
    local raw=ctx.input
    -- Preserve the existing filter order. The optional sink passes each
    -- choice through, then fills empty spots after upstream is exhausted.
    local yield=explicitEndTap(raw,ctx,env.engine.schema,yield) or yield
    local press=require("suishen_press").finish(raw,ctx,env.engine.schema,yield)
    local yield=press or yield
    local tail
    if #raw >= 6 and #raw <= 17 and raw:match("^[a-z]+$") then
        tail=require("suishen_alternatives").sink(raw,ctx,env.engine.schema,yield)
    end
    local yield=tail or yield
    local spec=exactForms(raw,ctx,env)
    local terms=activeTerms(raw,ctx,env)
    local prefix=activePrefix(raw,ctx,env)
    local amend=terms and offerTerms(raw,terms,yield)
        or prefix and offerPrefix(raw,prefix,yield,ctx:get_option("suishen_brand_slot"))
    local sink=amend or yield
    local accept=spec and surfacePage(raw,spec,sink)
    local send=accept or sink
    for c in input:iter() do
        if c.type~="suishen_form_seed" then send(c) end
    end
    if accept then accept(nil) end
    if amend then amend(nil) end
    if tail then tail(nil) end
    if press then press(nil) end
end
return M
