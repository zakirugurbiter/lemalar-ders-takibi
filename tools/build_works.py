"""Build eserler.json and parcalar/<eser>.json from the section lists of risale.online."""
import json, re, pathlib
TR = str.maketrans({"ı":"i","İ":"i","ü":"u","Ü":"u","ö":"o","Ö":"o","ç":"c","Ç":"c","ş":"s","Ş":"s","ğ":"g","Ğ":"g","â":"a","Â":"a","î":"i","Î":"i","û":"u","Û":"u","ā":"a","ī":"i","ū":"u"})
def slug(n):
    s = n.replace("İ","i").lower().translate(TR)
    s = re.sub(r"[’'‘`]", "-", s)
    s = re.sub(r"[^a-z0-9-]+", "-", s)
    return re.sub(r"-+", "-", s).strip("-")
ORD = ["Birinci","İkinci","Üçüncü","Dördüncü","Beşinci","Altıncı","Yedinci","Sekizinci","Dokuzuncu","Onuncu"]
TENS = {10:"On",20:"Yirmi",30:"Otuz"}
def ordinal(n):
    if n<=10: return ORD[n-1]
    t,u = divmod(n,10)
    if u==0: return {2:"Yirminci",3:"Otuzuncu"}[t]
    return TENS[t*10]+" "+ORD[u-1]
def seq(word, n): return [f"{ordinal(i)} {word}" for i in range(1,n+1)]
W = {}
W["sozler"]=("Sözler",379, seq("Söz",33))
W["lemalar"]=("Lem'alar",419, seq("Lem'a",33)+["Eser Duâsı"])
W["sualar"]=("Şuâlar",628, [f"{n} Şuâ".replace("On Birinci","Onbirinci") for n in ["Birinci","İkinci","Üçüncü","Dördüncü","Beşinci","Altıncı","Yedinci","Sekizinci","Dokuzuncu","Onuncu"]]+["Onbirinci Şuâ","Onikinci Şuâ","Onüçüncü Şuâ","Ondördüncü Şuâ","Onbeşinci Şuâ"])
W["mektubat"]=("Mektûbât",515, seq("Mektub",27)+["Fihriste-i Mektubât","Yirmi Sekizinci Mektub","Duâ","Yirmi Dokuzuncu Mektub","Otuzuncu Mektub","Otuz Birinci Mektub","Otuz İkinci Mektub","Otuz Üçüncü Mektub","Münâzarât","Hutbe-i Şâmiye"])
W["zulfikar"]=("Zülfikār",375,["Risâle-i Nûr’un, felsefenin yalnız muzır kısmına hücûm ettiğine dâir bir mektûb","Risâle-i Nûr hakkında gelecek i‘tirâzlara cevab olmak üzere yazılan bir mektûb","Onuncu Söz","Yirmi Beşinci Söz","On Dokuzuncu Mektub"])
W["tilsimlar"]=("Tılsımlar",164,["Birinci Söz","On Dördüncü Lem‘a’nın İkinci Makamı","On Birinci Söz","On Altıncı Söz","Yirminci Mektub’un Onuncu Kelimesi","On Birinci Kelime","Onuncu Kelimenin Zeyli","Yirmi İkinci Söz’ün İkinci Makamı","Yirmi Dördüncü Mektub","Yirmi Altıncı Söz","Yirmi Yedinci Söz’ün Zeyli","Yirmi Dokuzuncu Söz’ün İkinci Maksadı","Otuzuncu Söz’ün İkinci Maksadı","Yirmi Dördüncü Söz’ün Beşinci Dalı","Otuz Birinci Söz’ün Dördüncü Esası","Dördüncü Şuâ‘ın Birinci Mertebesi","Hasan Feyzi’nin Bir Kasîdesi","Duâ"])
W["siracun-nur"]=("Sirâcü'n-Nûr",309,["Üçüncü Şuâ","Yirmi Beşinci Lem‘a","Yirmi Altıncı Lem‘a","Dördüncü Şuâ","On Üçüncü Lem‘a","Otuz Üçüncü Mektub","On İkinci Şuâ","Beşinci Şuâ","Dua"])
W["asa-yi-musa"]=("Asâ-yı Mûsâ",318,seq("Mes’ele",11)+[f"{ordinal(i)} Huccet-i Îmâniye" for i in range(1,12)]+["Yirminci Lem‘a","Yirmi Birinci Lem‘a","On Dokuzuncu Lem‘a","Şükür Risâlesi","Hulâsatü’l-Hulâsa","Dua"])
W["mesnevi-i-nuriye"]=("Mesnevî-i Nûriye",294,["Mukaddeme","Lem‘alar Risâlesi","Reşhalar Risâlesi","Lâsiyyemâlar","Katre Risâlesi","Katre’nin Zeyli","Habâb Risalesi","Zeylü’l-Habâb","Habbe Risâlesi","Zeylü’l-Habbe","Zeylü’z-Zeyl","Zehre Risâlesi","Zerre Risâlesi","Şemme Risâlesi","Onuncu Risâle","On Dördüncü Reşha","Şu‘le Risâlesi","Şu‘le’nin Zeyli","Nokta Risâlesi","On Dördüncü Lem‘a’nın İkinci Makamı","Duâ"])
W["sikke-i-tasdik-i-gaybi"]=("Sikke-i Tasdîk-i Gaybî",250,["Risâle-i Nûr'un Mahiyetine ve Hizmet-i Kur'âniye'ye Dâir Bir Kısım Mektublar – I","Birinci Şuâ","Sekizinci Şuâ","Yirmi Sekizinci Lem‘a","On Sekizinci Lem‘a","Sekizinci Lem‘a","Risâle-i Nûrun Mahiyetine ve Hizmet-i Kur'âniye'ye Dâir Bir Kısım Mektublar - II"])
W["isaratul-i-caz"]=("İşârâtü'l-İ'câz",284,["Tenbîh","İfâdetü'l-merâm","Kur'ân nedir? Ta'rîfi nasıldır?","Fâtiha Sûresi'nin Tefsîri","Bakara Sûresi'nin Tefsîri","Ecnebî Feylesofların Kur'ân-ı Kerîm Hakkındaki Şehâdetleri","Duâ"])
W["genclik-rehberi"]=("Gençlik Rehberi",83,["Câzibedâr bir fitne içinde bulunan ve daha aklını kaybetmeyen bazı gençlerle bir muhâveredir","Bir zaman Eskişehir Hapishanesinin penceresinde oturmuştum","Birden ihtar edilen bir mes'ele-i mühimme","Birkaç bîçare gençlere verilen bir tenbîh, bir ders ve bir ihtârdır","Risâle-i Nûr talebeleri tarafından sorulan bir suâle cevab","Leyle-i Kadir'de ihtâr edilen bir mes'ele-i mühimme","Yedinci Recâ","Altıncı Mesele","Dokuzuncu Şuâ‘","Dua"])
W["hanimlar-rehberi"]=("Hanımlar Rehberi",161,["Ehl-i îmân âhiret hemşirelerim olan kadınlar tâifesiyle bir muhâveredir","İhtiyâr kadınlara ehemmiyetli bir müjde.. ve bekâr kalmak isteyen genç kızlara bir ihtâr","Gāyet ehemmiyetli bir hakîkate gāyet kısa bir işaret","“Neden sünnet-i seniyeye muhâlif olarak mücerred kaldın, yani evlenmedin?” suâline cevab","İhtiyârlar Risâlesi’nden Yedi Recâ","Yirmi Dördüncü Lem‘a","Lemeât Risâlesi’nden","Yedinci Mektub","Münâzarât Risâlesi’nden","Otuz İkinci Söz’ün Üçüncü Mevkıfı’ndan","Münâcât","On Yedinci Mektub","Çocuk vefeyâtıyla münâsebetdâr bir mektub parçası","Emirdağı’nın ma‘nîdar bir hâtırası","Risâle-i Nûr’un fıtrî talebeleri","On İkinci Nota","Altıncı Söz","Yirmi Birinci Söz","Duâ"])
W["bes-risale"]=("Beş Risâle",94,["Birinci Söz","Yazı Mektubu","Onuncu Huccet-i Îmâniye","Altıncı Huccet-i Îmâniye","Mu‘cizât-ı Ahmediye (asm)","İhlâs Risâlesi","Tabiat Risâlesi"])
W["barla-lahikasi"]=("Barla Lâhikası",368,["Yirmi Yedinci Mektub’un mukaddimesi","Yirmi Sekizinci Mektub’un Yedinci Mes’elesi"]+[f"Mektub {i}" for i in range(1,298)]+["Dua"])
W["kastamonu-lahikasi"]=("Kastamonu Lâhikası",343,[f"Mektup {i}" for i in range(1,170)]+["Dua"])
W["emirdag-lahikasi-1"]=("Emirdağ Lâhikası 1",464,[f"Mektup {i}" for i in range(1,161)]+["Dua"])
W["emirdag-lahikasi-2"]=("Emirdağ Lâhikası 2",475,["Mektub 161"]+[f"Mektup {i}" for i in range(162,353)]+["Dua"])
W["emirdag-lahikasi-3"]=("Emirdağ Lâhikası 3",460,[f"Mektup {i}" for i in range(353,504)]+["Dua"])
W["emirdag-lahikasi-4"]=("Emirdağ Lâhikası 4",562,[f"Mektup {i}" for i in range(504,719)])
W["secme-lahikalar"]=("Seçme Lâhikalar",318,["Risâle-i Nûr","Risâle-i Nûr’un Gâyesi","Risâle-i Nûr’un Mâhiyeti","Husrev Efendi’nin Bâzı Husûsiyetleri","Risâle-i Nûr Talebesinin Vazîfesi","Risâle-i Nûr Talebelerinin Hüsn-ü Âkıbetleri","Husrev Efendi ve Tevâfuklu Kur’ân-ı Kerîm","Hazret-i Üstâdın Takvâsı","Hazret-i Üstâdın Husûsiyetleri","Hazret-i Üstâdın Gâyesi","Risâle-i Nûr Talebelerinin Şahs-ı Ma‘nevîsi","Hazret-i Üstâdın Târihçe-i Hayâtı","Husrev Efendi’nin Hizmetleri","Husrev Efendi’nin Hayrü’l-Halef Olması","Risâle-i Nûr ile Hizmetin Kıymeti","Risâle-i Nûr ile Hizmetin Mükâfâtı","Risâle-i Nûr’un Husûsiyetleri","Risâle-i Nûr Talebelerinin Birbirine Karşı Sorumlulukları","Risâle-i Nûr Talebesinin Husûsiyetleri","Hazret-i Üstâdın Müceddidliği","Muhtelif Mes’eleler"])
W["muhakemat"]=("Muhâkemât",162,None)
W["nurun-ilk-kapisi"]=("Nur'un İlk Kapısı",157,None)
W["lahikaya-parlak-bir-zeyl"]=("Lâhikaya Parlak Bir Zeyl",229,None)
ORDER=["sozler","lemalar","mektubat","sualar","isaratul-i-caz","mesnevi-i-nuriye","muhakemat","asa-yi-musa","zulfikar","tilsimlar","siracun-nur","sikke-i-tasdik-i-gaybi","genclik-rehberi","hanimlar-rehberi","bes-risale","nurun-ilk-kapisi","barla-lahikasi","kastamonu-lahikasi","emirdag-lahikasi-1","emirdag-lahikasi-2","emirdag-lahikasi-3","emirdag-lahikasi-4","secme-lahikalar","lahikaya-parlak-bir-zeyl"]
detailed = json.load(open("tools/lemalar_detayli.json"))
out = pathlib.Path("parcalar"); works=[]
for wid in ORDER:
    name, pages, secs = W[wid]
    parts=[]
    if secs is None:
        for a in range(1, pages+1, 2):
            parts.append(dict(id=f"{wid}:p{a}", lema=name, title=f"Sayfa {a}–{min(a+1,pages)}", p1=a, p2=min(a+1,pages)))
    else:
        done_lemas=set()
        if wid=="lemalar":
            parts=[dict(p) for p in detailed["parts"]]
            done_lemas={p["lema"] for p in parts}|{"Beşinci Lem'a","Altıncı Lem'a","Sekizinci Lem'a","Dokuzuncu Lem'a"}
        for i,s in enumerate(secs):
            if s in done_lemas: continue
            parts.append(dict(id=f"{wid}:s{i+1}", lema=s, title="Tamamı", slug=slug(s), sec=True))
    for p in parts: p.setdefault("work", wid)
    data={"version":detailed["version"] if wid=="lemalar" else 1,"work":wid,"name":name,"pages":pages,"parts":parts,"ota":detailed["ota"] if wid=="lemalar" else {}}
    json.dump(data, open(out/f"{wid}.json","w"), ensure_ascii=False, indent=0)
    works.append(dict(id=wid,name=name,pages=pages,count=len(parts),detailed=(wid=="lemalar")))
json.dump({"version":1,"works":works}, open("eserler.json","w"), ensure_ascii=False, indent=1)
# root parcalar.json stays the Lem'alar list for older app versions
lem=json.load(open(out/"lemalar.json")); json.dump({k:lem[k] for k in ("version","parts","ota")}, open("parcalar.json","w"), ensure_ascii=False, indent=1)
for w in works: print(w["id"], w["count"])
