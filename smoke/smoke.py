import subprocess as sp,sys,time,json,hashlib,re,os,html
from fpdf import FPDF
P="com.universitydz.app"; os.makedirs("shots",exist_ok=True); fails=[]
def sh(c,**k): return sp.run(["adb","shell",c],capture_output=True,text=True,**k).stdout
def adb(*a): return sp.run(["adb",*a],capture_output=True)
def shot(n):
    time.sleep(1.2); open(f"shots/{n}.png","wb").write(adb("exec-out","screencap","-p").stdout); print("SHOT",n,flush=True)
def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml"); x=sh("cat /sdcard/u.xml")
        if "<node" in x: break
        time.sleep(1)
    out=[]
    for m in re.finditer(r"<node [^>]*>",x):
        g=dict(re.findall(r'([\w-]+)="([^"]*)"',m.group(0))); b=list(map(int,re.findall(r"\d+",g["bounds"])))
        out.append((html.unescape(g["text"] or g["content-desc"]),(b[0]+b[2])//2,(b[1]+b[3])//2))
    return out
def tap(t,exact=True,must=True):
    for _ in range(5):
        ns=[n for n in nodes() if (n[0]==t if exact else t in n[0])]
        if ns: sh(f"input tap {ns[0][1]} {ns[0][2]}"); time.sleep(2); return True
        time.sleep(1)
    print("MISSING",t)
    if must: fails.append(t); print([n[0] for n in nodes() if n[0]])
def expect(t):
    for _ in range(5):
        ns=nodes(); ok=any(t in n[0] for n in ns)
        if ok: break
        time.sleep(1)
    print("EXPECT",t,ok,flush=True)
    if not ok: fails.append("expect "+t); print([n[0] for n in ns if n[0]])
def monkey(*ev):
    open("m","w").write("type= raw events\ncount= 1\nspeed= 1.0\nstart data >>\n"+"\n".join(ev)+"\n"); adb("push","m","/data/local/tmp/m"); o=sh("monkey -f /data/local/tmp/m 1"); print("monkey",o[-150:].strip()); time.sleep(2)
def back(n=1):
    for _ in range(n): sh("input keyevent 4"); time.sleep(2)
def restart(): sh(f"am force-stop {P}"); sh(f"am start -W -n {P}/.MainActivity"); time.sleep(4)
def alive(w):
    if not sh(f"pidof {P}").strip(): fails.append("crash at "+w); print(sh("logcat -d -b crash")[-4000:])
f=FPDF(); f.set_font("Helvetica",size=16)
for i in range(60):
    f.add_page(); f.set_font_size(30); f.cell(0,20,f"Page {i+1}",new_x="LMARGIN",new_y="NEXT"); f.set_font_size(13)
    for j in range(24): f.cell(0,9,f"{j+1}. Soit f une fonction continue sur [a,b]. Montrer que f est bornee.",new_x="LMARGIN",new_y="NEXT")
data=bytes(f.output()); open("t.pdf","wb").write(data); sha=hashlib.sha256(data).hexdigest()
def it(i,d,l,s,m,ar,c,t,u="USTHB",y="2022-2023"): return dict(id=i,domain=d,level=l,semester=s,module=m,module_ar=ar,category=c,title=t,university=u,year=y,pages=60,size=len(data),sha256=sha,url="https://github.com/none/none.pdf")
I=[it("a1","MI","L1","S1","Analyse 1","تحليل 1","Examens","Examen final d'Analyse 1 (2022-2023)"),
it("a2","MI","L1","S1","Analyse 1","تحليل 1","Corrigés","Corrigé de l'examen d'Analyse 1 (2022-2023)"),
it("a3","MI","L1","S1","Analyse 1","تحليل 1","Cours","Polycopié : suites, fonctions et développements limités","Univ. Béjaïa",None),
it("a4","MI","L1","S1","Analyse 1","تحليل 1","TD","Série de TD n°3 : continuité et dérivabilité"),
it("a5","MI","L1","S1","Algèbre 1","جبر 1","Résumés","Résumé d'Algèbre 1"),
it("b1","Droit","L2","S3","Droit commercial","قانون تجاري","Cours","محاضرات في القانون التجاري","جامعة الجزائر 1","2021")]
print(adb("install","-r",sys.argv[1]).stdout[-200:])
def put(txt,dst):
    open("tmpf","wb").write(txt); adb("push","tmpf","/data/local/tmp/f"); sh("chmod 644 /data/local/tmp/f"); sh(f"run-as {P} sh -c 'mkdir -p files/datastore files/pdfs; cp /data/local/tmp/f files/{dst}'")
put(json.dumps({"downloads":[I[0]],"favorites":[I[5]]}).encode(),"datastore/library.json"); put(data,"pdfs/a1.pdf")
mods=[dict(id="1",name="Analyse 1",coefficient=4.0,credit=6,continuous=12.0,exam=7.5),dict(id="2",name="Algèbre 1",coefficient=3.0,credit=6,continuous=11.0),dict(id="3",name="Anglais",coefficient=1.0,credit=18,weighting="EXAM_ONLY",exam=13.0)]
put(json.dumps({"semesters":[mods,[]]}).encode(),"datastore/calculator.json")
sh("settings put system pointer_location 0; settings put secure immersive_mode_confirmations confirmed")

w,h=map(int,re.findall(r"(\d+)x(\d+)",sh("wm size"))[-1]); d=2.625
sh("cmd locale set-app-locales "+P+" --locales fr"); restart(); expect("Domaines"); expect("6 documents")
if any("Pas de connexion" in n[0] for n in nodes()): fails.append("sync")
tap("Mathématiques et Informatique"); tap("L2"); tap("Semestre 2",must=False); tap("Semestre 4"); tap("Systèmes d'exploitation 1"); tap("Cours de systèmes",exact=False); expect("1 / 71"); shot("00_real"); restart()
tap("Mathématiques et Informatique"); tap("Analyse 1"); tap("Examen final",exact=False); expect("1 / 60")
for k,(page,frac) in enumerate([(1,0.0),(31,30/59)]):
    if page>1: tap(" / 60",exact=False); time.sleep(2); sh(f"input text {page}"); time.sleep(1); tap("Aller"); expect(f"{page} / 60")
    y=int(124*d+(h-248*d)*frac); y2=int(h*.93)
    sh(f"input swipe {w//2} {h//2} {w//2} {h//2-90} 900; input swipe {w-25} {y} {w-25} {y2} 1200"); shot(f"t{k}"); expect("60 / 60")
sh(f"input swipe {w//2} {h//2} {w//2} {h//2+90} 900; input swipe {w-25} {int(h-124*d)} {w-25} {int(h*.05)} 1200"); shot("t9"); expect("1 / 60")
alive("end"); print("CRASHLOG",[l for l in sh("logcat -d -b crash").splitlines() if "universitydz" in l][:20]); print("FAILS",fails)
from PIL import Image
import base64,io,glob
for g in range(0,30,6):
    fs=sorted(glob.glob("shots/*.png"))[g:g+6]
    if not fs: break
    ims=[Image.open(x).convert("RGB").resize((360,800)) for x in fs]; W=Image.new("RGB",(360*len(ims),800)); [W.paste(i,(360*k,0)) for k,i in enumerate(ims)]
    b=io.BytesIO(); W.save(b,"JPEG",quality=72); W.save(f"shots/sheet{g//6}.jpg",quality=85)
    s=base64.b64encode(b.getvalue()).decode(); print(f"B64 {g//6} BEGIN"); [print(f"B64 {g//6} {s[i:i+3000]}") for i in range(0,len(s),3000)]
sys.exit(bool(fails))
