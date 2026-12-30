"""Writes a tar of one-byte files with realistic names (English, Telugu, Hindi) for the emulator."""
import io, random, sys, tarfile
r = random.Random(42)
EN = "photo image invoice report scan resume ticket bill statement holiday family music song video lecture notes project design draft final backup export receipt certificate marks hall bank salary travel hotel flight train passport school college assignment chapter solution model index data chart budget plan meeting agenda minutes contract letter offer aadhaar pan card license policy quote order menu recipe".split()
TE = "రాము సీత లక్ష్మి వెంకటేశ్వర శ్రీనివాస్ పాటలు కవితలు పెళ్ళి ఫోటోలు పుస్తకం తెలుగు వంటలు కథలు అమ్మ నాన్న హైదరాబాద్ విజయవాడ గుంటూరు".split()
HI = "मीरा राम शादी फोटो गाने कविता किताब हिंदी दिल्ली परिवार त्योहार दीवाली रेसिपी पढ़ाई परीक्षा".split()
def word():
    n = r.randrange(10)
    return r.choice(TE if n < 2 else HI if n == 2 else EN)
def name(i):
    d = "2026%02d%02d" % (r.randint(1, 12), r.randint(1, 28)); n = r.randrange(20)
    if n < 7: return "IMG_%s_%06d.jpg" % (d, i)
    if n < 10: return "Screenshot_%s-%06d_%s.png" % (d, i, r.choice(EN))
    if n < 12: return "VID-%s-WA%05d.mp4" % (d, i)
    return "%s%s%s_%d.%s" % (word(), r.choice([" ", "-", "_", "."]), word(), i, r.choice(["pdf", "docx", "mp3", "xlsx"]))
count, out = int(sys.argv[1]), sys.argv[2]
with tarfile.open(out, "w", format=tarfile.GNU_FORMAT) as t:
    for i in range(count):
        info = tarfile.TarInfo("qs/d%03d/%s" % (i // 500, name(i))); info.size = 1; info.mode = 0o664
        info.mtime = 1_780_000_000 + i
        t.addfile(info, io.BytesIO(b"x"))
