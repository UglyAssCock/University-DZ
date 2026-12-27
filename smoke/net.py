import sys,time; sys.path.insert(0,"scripts"); import hunter as h
h.MAX_NEW_PER_TARGET=4
g=h.Gemini("AIzaInvalid")
x=h.Hunter(g,"o/r")
for i in (0,18,60,150,200):
    t=x.targets[i]; print("==",t["id"]); u=h.duckduckgo(t,h.FOCUS[i%5]); print(len(u),"links"); d=[]; x.download(u,d,time.monotonic()+100)
    for q in d: print("   ",q.pages,"p text",len(q.text),"scan",bool(q.first_page_pdf),q.source_url[:90],"|",q.text[:80])
try: g.search(x.targets[0],x.domains["ST"],["cours"])
except Exception as e: print("bad key ->",type(e).__name__,e)
