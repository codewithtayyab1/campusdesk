#!/usr/bin/env python3
"""Study sheet for the CampusDesk viva. Written so the student can read it aloud."""

from pathlib import Path

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Inches, Pt, RGBColor

OUT = Path(__file__).resolve().parent / "CampusDesk-Viva-Guide.docx"
FONT = "Times New Roman"
INK = RGBColor(0x1C, 0x19, 0x15)
MUTED = RGBColor(0x6E, 0x67, 0x5C)


def set_run_font(run, size=12, bold=False, italic=False, color=INK):
    run.font.name = FONT
    run.bold = bold
    run.italic = italic
    run.font.size = Pt(size)
    run.font.color.rgb = color
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    for attr in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rfonts.set(qn(attr), FONT)


def shade(cell, hex_color):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), hex_color)
    shd.set(qn("w:val"), "clear")
    tc_pr.append(shd)


def borders(cell):
    tc_pr = cell._tc.get_or_add_tcPr()
    box = OxmlElement("w:tcBorders")
    for edge in ("top", "left", "bottom", "right"):
        element = OxmlElement(f"w:{edge}")
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), "4")
        element.set(qn("w:color"), "1C1915")
        box.append(element)
    tc_pr.append(box)


def p(document, text, size=12, bold=False, italic=False, align="left", before=0, after=8, color=INK):
    para = document.add_paragraph()
    para.alignment = {
        "left": WD_ALIGN_PARAGRAPH.LEFT,
        "center": WD_ALIGN_PARAGRAPH.CENTER,
        "justify": WD_ALIGN_PARAGRAPH.JUSTIFY,
    }[align]
    para.paragraph_format.space_before = Pt(before)
    para.paragraph_format.space_after = Pt(after)
    para.paragraph_format.line_spacing = 1.15
    run = para.add_run(text)
    set_run_font(run, size, bold, italic, color)
    return para


def h(document, text, level=1):
    para = document.add_heading(text, level=level)
    for run in para.runs:
        set_run_font(run, 16 if level == 1 else 13, bold=True)
    para.paragraph_format.space_before = Pt(14)
    para.paragraph_format.space_after = Pt(6)
    return para


def bullet(document, text):
    para = document.add_paragraph(style="List Bullet")
    para.clear()
    para.paragraph_format.left_indent = Cm(1.0)
    para.paragraph_format.space_after = Pt(2)
    para.paragraph_format.line_spacing = 1.15
    run = para.add_run(text)
    set_run_font(run, 12)
    return para


def qa(document, number, question, short, detail, english):
    p(document, f"{number}. {question}", bold=True, before=10, after=2)
    p(document, "Seedha jawab: " + short, after=2)
    p(document, detail, align="justify", after=2)
    p(document, "English: " + english, italic=True, color=MUTED, after=8)


def table(document, headers, rows):
    grid = document.add_table(rows=1 + len(rows), cols=len(headers))
    grid.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, header in enumerate(headers):
        cell = grid.rows[0].cells[i]
        cell.text = ""
        para = cell.paragraphs[0]
        para.paragraph_format.space_after = Pt(0)
        para.paragraph_format.line_spacing = 1.0
        run = para.add_run(header)
        set_run_font(run, 11, bold=True, color=RGBColor(0xF6, 0xF1, 0xE7))
        shade(cell, "1C1915")
        borders(cell)
    for r, row in enumerate(rows):
        for c, value in enumerate(row):
            cell = grid.rows[r + 1].cells[c]
            cell.text = ""
            para = cell.paragraphs[0]
            para.paragraph_format.space_after = Pt(0)
            para.paragraph_format.line_spacing = 1.0
            run = para.add_run(value)
            set_run_font(run, 11)
            if r % 2 == 1:
                shade(cell, "F6F1E7")
            borders(cell)
    p(document, "", after=4)


def build():
    document = Document()
    normal = document.styles["Normal"]
    normal.font.name = FONT
    normal.font.size = Pt(12)
    normal.font.color.rgb = INK
    section = document.sections[0]
    section.page_width = Cm(21.0)
    section.page_height = Cm(29.7)
    section.top_margin = Inches(0.9)
    section.bottom_margin = Inches(0.85)
    section.left_margin = Inches(1)
    section.right_margin = Inches(1)
    document.core_properties.author = "Muhammad Tayyab"
    document.core_properties.title = "CampusDesk viva guide"
    footer = section.footer.paragraphs[0]
    footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = footer.add_run("CampusDesk viva guide  ·  Muhammad Tayyab  ·  sirf parhne ke liye")
    set_run_font(run, 9, italic=True, color=MUTED)

    p(document, "CAMPUSDESK", 22, True, align="center", before=6, after=0)
    p(document, "Viva ki taiyari", 16, True, align="center", after=2)
    p(document, "Muhammad Tayyab", 12, align="center", after=2)
    p(
        document,
        "Ye file teacher ko submit nahi karni. Ye aap ke parhne ke liye hai. Har sawal ka pehla jumla yaad karo. Detail tab bolni hai jab teacher kahe: thora aur samjhao.",
        italic=True,
        align="center",
        color=MUTED,
        after=8,
    )

    h(document, "1. Pehle 40 second mein ye bolo")
    p(
        document,
        "Sir, mera project CampusDesk hai. Ye ek Android app hai aur us ke sath ek server. Student apne courses, assignments, notes aur marks ek jagah rakhta hai. Phone sirf screen hai. Asal data aur GPA ka hisaab server pe hota hai, SQLite file mein. Password bcrypt se hash hota hai, aur login ke baad JWT token se pata chalta hai ke ye kaun sa student hai. Do students ek dusre ka data nahi dekh sakte.",
        align="justify",
    )
    p(document, "Bas. Ruko. Teacher khud agla sawal poochhe ga.", italic=True, color=MUTED)

    h(document, "2. Project ek nazar mein")
    p(
        document,
        "Masla ye hai ke semester ki cheezen bikhar jati hain: deadline chat mein, notes alag app mein, marks spreadsheet mein. CampusDesk un ko ek desk pe lata hai. Ye university ka official portal nahi hai. Ye ek student ka apna semester desk hai.",
        align="justify",
    )
    table(
        document,
        ["Cheez", "Kya hai", "Aap ke lafzon mein"],
        [
            ["Phone", "Kotlin, Jetpack Compose", "Front end. Buttons aur screens."],
            ["Server", "Kotlin, Ktor, port 8741", "Back end. Rules yahin hain."],
            ["Database", "SQLite, ek file", "Saari rows isi file mein."],
            ["Login", "bcrypt + JWT", "Password save nahi. Token 7 din."],
            ["GPA", "Server pe formula", "Phone formula khud nahi ginthaa."],
        ],
    )
    p(document, "Demo login: demo@campusdesk.app   password: demo1234", bold=True)
    p(document, "Demo student ka naam Ayesha Khan hai, BS Computer Science, semester 5. Char courses hain aur GPA 3.50 banta hai.", after=6)

    h(document, "3. Board pe ye teen dabbe banao")
    p(document, "Phone  →  JSON + token  →  Ktor server  →  SQL  →  SQLite", bold=True, align="center")
    bullet(document, "Phone screen dikhata hai aur request bhejta hai.")
    bullet(document, "Server token check karta hai, numbers check karta hai, GPA nikalta hai.")
    bullet(document, "SQLite file mein 5 tables hain: users, courses, assignments, notes, grades.")
    p(
        document,
        "Agar teacher kahe ke logic phone pe kyun nahi, ye bolo: agar GPA phone pe ho aur baad mein koi doosri screen bhi ban jaye, dono alag hisaab kar sakte hain. Is liye hisaab ek hi jagah hai, server pe.",
        align="justify",
    )

    h(document, "4. Folder ka naksha")
    bullet(document, "android — phone ki app. Android Studio isi folder ko kholta hai.")
    bullet(document, "server — Ktor. Chalane ka command: gradlew.bat run")
    bullet(document, "server/data/campusdesk.db — ye file tab banti hai jab server pehli dafa chalta hai.")
    bullet(document, "docs/CampusDesk-Project-Report.docx — printed report.")
    bullet(document, "README.md — run karne ke commands.")
    p(document, "Package name: app.campusdesk. Android 8 (API 26) ya us se naya phone.", after=6)

    h(document, "5. Screens, seedhi zaban mein")
    table(
        document,
        ["Screen", "Kya hota hai"],
        [
            ["Sign in", "Server address, naya account, ya demo fill."],
            ["Home", "Naam, open tasks, overdue, GPA, agli deadlines."],
            ["Courses", "Course add. Andar us course ke tasks, notes, marks."],
            ["Tasks", "Filter: Open, Overdue, Done, All. Status tap se aage badhta hai."],
            ["Notes", "Search. Note course ke sath ho sakti hai, ya personal."],
            ["Grades", "GPA, scale ki table, har course ka percentage."],
            ["Profile", "Naam, program, semester badlo. Email nahi badalti. Sign out."],
        ],
    )

    h(document, "6. Login ka safar, step by step")
    bullet(document, "Student email aur password bhejta hai: POST /api/auth/login.")
    bullet(document, "Server email ko chhote letters mein karta hai, phir users table mein dhoondhta hai.")
    bullet(document, "Password ko bcrypt se check karta hai. Database mein password ki asli line nahi hoti, sirf hash.")
    bullet(document, "Sahi ho to server JWT banata hai. Us ke andar user ki id hoti hai, aur 7 din ki expiry.")
    bullet(document, "Phone token ko DataStore mein rakh leta hai. Agli har request pe header jata hai: Authorization: Bearer token.")
    bullet(document, "Server har baar signature aur expiry check karta hai, phir uid nikal kar sirf usi user ki rows deta hai.")
    bullet(document, "Agar token kharab ho to 401. Phone token bhool kar wapas sign-in pe le jata hai.")
    bullet(document, "Sign out sirf phone se token mitaata hai. Server pe koi session table nahi, is liye server pe alag se logout ki row nahi.")

    h(document, "7. Paanch tables")
    table(
        document,
        ["Table", "Yaad rakhne wali baat"],
        [
            ["users", "email unique hai. password_hash bcrypt hai. program aur semester bhi hain."],
            ["courses", "code, title, instructor, credit hours 1 se 6, colour."],
            ["assignments", "course ke sath. due time, priority LOW MEDIUM HIGH, status TODO / IN_PROGRESS / DONE."],
            ["notes", "course ho bhi sakta hai aur nahi bhi. Personal note ka course khali hota hai."],
            ["grades", "score, max score, weight. Weight us item ka hissa hai, jaise midterm 30."],
        ],
    )
    p(
        document,
        "Id random UUID hai, phone khud id nahi banata. Foreign key database mein nahi lagayi. Course delete hone pe server ek hi transaction mein us course ke tasks, notes aur marks bhi delete kar deta hai. Ye code mein dikhta hai, is liye viva mein keh sakte ho ke cascade kahan hai.",
        align="justify",
    )

    h(document, "8. GPA, board pe aise likhna")
    p(document, "percentage = sum( (score / max) × weight ) / sum(weight) × 100", align="center", italic=True)
    p(
        document,
        "Percentage ko do decimal tak round karo, phir band pe rakho. 85 ya us se upar = 4.0. 80 se 84.99 = 3.7. 75 se 79.99 = 3.3. 70 se 74.99 = 3.0. Neeche 50 = 0. Beech ki bands report mein hain: 2.7, 2.3, 2.0, 1.0.",
        align="justify",
    )
    p(
        document,
        "Semester GPA = har course ke points × us ke credit hours, ka average. Jis course pe koi mark hi nahi, usay chhor do. Warna khali course GPA ko zero ki taraf kheench leta. Weight 0 se 100 ke beech hona chahiye. Score 0 aur maximum ke beech.",
        align="justify",
    )
    p(
        document,
        "Ye scale university ka official transcript nahi hai. Ye teaching scale hai. Grades screen wahi table dikhati hai jo server bhejta hai, taake phone aur server alag hisaab na karein.",
        align="justify",
    )

    h(document, "9. Security, chaar jumle")
    bullet(document, "Galat email aur galat password dono pe ek hi jumla: Email or password is wrong. Is se pata nahi chalta ke account maujood hai ya nahi.")
    bullet(document, "Doosre student ka course id bhejo to 404, jaise woh cheez hai hi nahi. 403 nahi, taake ye na pata chale ke row kisi aur ki hai.")
    bullet(document, "Token HMAC SHA-256 se sign hota hai. Secret code mein dev ke liye hai. Asal machine pe JWT_SECRET environment variable se badal sakte hain.")
    bullet(document, "Lab mein HTTP clear hai, kyunke certificate ke baghair demo ho sake. Bahar nikalna ho to HTTPS lagana hai aur phone se cleartext hataana hai. Ye limitation khud bol dena. Teacher ko achha lagta hai.")

    h(document, "10. Status codes jo yaad rehne chahiye")
    table(
        document,
        ["Code", "Kab"],
        [
            ["200", "Theek. Login, list, update."],
            ["201", "Nayi cheez ban gayi. Register, naya course, naya task."],
            ["204", "Delete ho gaya. Body khali."],
            ["400", "Field galat. Password chhota, marks range se bahar."],
            ["401", "Token nahi, ya password galat."],
            ["404", "Row nahi mili, ya doosre user ki hai."],
            ["409", "Ye email pe account pehle se hai."],
        ],
    )

    h(document, "11. Sawal aur jawab")
    p(document, "Pehla jumla bol kar ruk jao. Detail sirf tab, jab teacher aage badhaye.", italic=True, color=MUTED)

    questions = [
        (
            "Project kis cheez ka hai?",
            "Ek student ke semester ka desk: courses, deadlines, notes, aur GPA.",
            "Phone screens hain. Server data rakhta hai aur GPA nikalta hai. Ye official result card nahi hai.",
            "It is a semester desk for one student: courses, deadlines, notes, and a GPA computed on the server.",
        ),
        (
            "Front end aur back end kya hai?",
            "Front end Android app hai, Kotlin aur Jetpack Compose. Back end Ktor server hai, SQLite ke sath.",
            "Dono Kotlin mein hain taake JSON ek jaisa rahe. Phone Ktor client se baat karta hai.",
            "The front end is a Kotlin Jetpack Compose app. The back end is a Ktor server with SQLite.",
        ),
        (
            "Kotlin kyun?",
            "Android ki official language hai, aur server bhi Kotlin mein hai.",
            "Ek hi language se phone aur API dono samajh aa jate hain. Java bhi chalti, lekin Android ab Kotlin pe hai.",
            "Kotlin is the current Android language, and the server uses it too, so both sides share one style.",
        ),
        (
            "Jetpack Compose kya hai?",
            "Android pe UI likhne ka naya tareeqa hai. XML layouts ki jagah Kotlin functions se screen banti hai.",
            "Har screen ek composable hai. Home, courses, tasks, notes, grades alag screens hain, neeche navigation bar hai.",
            "Compose draws the UI from Kotlin functions instead of XML layouts.",
        ),
        (
            "Ktor kya hai?",
            "Kotlin ka web framework hai. Is se REST API banti hai.",
            "Server Netty pe port 8741 pe chalta hai, har network interface pe, taake phone same Wi-Fi se mil sake.",
            "Ktor is the Kotlin HTTP framework. The API listens on port 8741.",
        ),
        (
            "Database SQLite kyun, MySQL kyun nahi?",
            "Ek file kaafi hai. Lab ke computer pe alag database install nahi karna padta.",
            "File ka naam campusdesk.db hai, server/data ke andar. Delete karke server dobara chalao to demo data wapas aa jata hai.",
            "SQLite is a single file, so the project runs without installing a database server.",
        ),
        (
            "Exposed kya hai?",
            "Kotlin ki library hai jo SQL ko code mein likhwaye. Queries parameters se jaati hain, string jod kar nahi.",
            "Is se SQL injection ka dar kam hota hai, kyunke value query ke andar chipkai nahi jaati.",
            "Exposed writes SQL from Kotlin. Values are parameters, not pasted into the query string.",
        ),
        (
            "Password kaise save hota hai?",
            "Asli password save nahi hota. bcrypt hash save hota hai, cost 12.",
            "Login pe wahi hash check hota hai. Database leak ho bhi jaye to password seedha nahi milta. bcrypt is liye slow hai ke koi jaldi se crores guesses na laga sake.",
            "The password is stored as a bcrypt hash at cost 12, never as plain text.",
        ),
        (
            "JWT kya hai aur session table kyun nahi?",
            "JWT ek signed token hai. Us mein user id aur expiry hai. Server usay verify kar leta hai, is liye session ki alag table nahi.",
            "Sign out phone se token mita deta hai. Token 7 din baad khud expire hota hai. Koi token chura le to 7 din tak chal sakta hai. Ye limit bol dena.",
            "A JWT is a signed token with the user id and a seven-day expiry. The server does not keep a session row.",
        ),
        (
            "Do students ka data alag kaise rehta hai?",
            "Har query mein user id token se aati hai, request ke body se nahi.",
            "Doosre ka course mangne pe 404 aata hai, 403 nahi. Is se ye pata nahi chalta ke wo row maujood hai.",
            "Every query filters on the user id inside the token. Another student's course looks like it does not exist.",
        ),
        (
            "401 aur 404 mein farq?",
            "401 ka matlab login nahi ya token kharab. 404 ka matlab ye row is account ki nahi.",
            "Galat password bhi 401 hai. Duplicate email 409 hai. Galat field 400 hai.",
            "401 means the caller is not signed in. 404 means that row is not available to this account.",
        ),
        (
            "GPA kaun nikalta hai?",
            "Server. Phone sirf woh number dikhata hai jo server bhejta hai.",
            "Formula weighted percentage hai, phir 4.0 band, phir credit hours se average. Khali course shamil nahi.",
            "The server computes the GPA. The phone only displays it.",
        ),
        (
            "Weight ka matlab?",
            "Us mark ka hissa course mein. Quiz 10 ho, midterm 30. Ye 100 mein se hissa hai.",
            "Ek item ki weight 0 se bari aur 100 se chhoti ya barabar honi chahiye. Score maximum se zyada nahi ho sakta.",
            "Weight is that item's share of the course, for example 30 for a midterm.",
        ),
        (
            "Course delete karo to kya hota hai?",
            "Us course ke assignments, notes aur grades bhi usi waqt delete ho jate hain.",
            "Ye ek database transaction hai. Beech mein ruk gaya to aadha data nahi reh jata.",
            "Deleting a course deletes its tasks, notes, and marks in one transaction.",
        ),
        (
            "Foreign key kyun nahi?",
            "Cascade code mein hai, taake viva mein woh lines dikha sako. SQLite file simple rehti hai.",
            "Har child row pe user id bhi hai, sirf course id pe bharosa nahi.",
            "The cascade is written in the service, in one transaction, instead of a database foreign key.",
        ),
        (
            "REST ka matlab is project mein?",
            "Alag URLs aur HTTP methods: GET list, POST create, PUT update, DELETE remove.",
            "Data JSON mein jaata hai. Token header mein hota hai, URL mein nahi.",
            "Each resource has a URL. GET reads, POST creates, PUT updates, DELETE removes. The body is JSON.",
        ),
        (
            "10.0.2.2 kya hai?",
            "Emulator ke liye ye aap ke computer ka address hai. Emulator ka apna localhost server nahi hota.",
            "USB phone pe adb reverse ke baad 127.0.0.1 use hota hai. Same Wi-Fi pe computer ka LAN IP Custom field mein likhte hain.",
            "10.0.2.2 is the emulator's name for the computer that is running the server.",
        ),
        (
            "HTTP clear kyun hai? Ye safe hai?",
            "Lab demo ke liye, taake certificate ke baghair chal jaye. Public internet ke liye safe nahi.",
            "Manifest mein cleartext is liye allowed hai. Production mein HTTPS hoga aur ye permission hat jayegi.",
            "Cleartext is only for the lab demo. A real deployment would use HTTPS.",
        ),
        (
            "Validation ki misaal do.",
            "Password kam az kam 6 characters. Semester 1 se 12. Credit hours 1 se 6. Email mein @ hona chahiye.",
            "Marks ordinary numbers hone chahiye. Note khali nahi ho sakti. Colour #RRGGBB jaisa hona chahiye.",
            "The server checks password length, semester, credit hours, email shape, marks, and colour.",
        ),
        (
            "Testing kya ki?",
            "Server ke tests asli routes chalate hain, ek temporary SQLite file pe.",
            "Do students banaye, ek doosre ka course nahi padh saka. 90 out of 100 se GPA 4.0 aaya. Course delete pe bacche bhi gaye. Demo login pe 4 courses aur GPA 3.50. Phone ki date test Asia/Karachi pe hai.",
            "Tests call the real API on a temporary database: isolation, GPA, cascade delete, and the demo account.",
        ),
        (
            "CRUD kahan hai?",
            "Courses, tasks, notes aur grades pe create, read, update, delete chaaron hain.",
            "Task ka status alag se PATCH se badalta hai, poori cheez dobara bheje baghair.",
            "Courses, tasks, notes, and grades all support create, read, update, and delete.",
        ),
        (
            "Agar server band ho to?",
            "Phone error dikhata hai: server tak nahi pahunch sake. Offline copy nahi hai.",
            "Ye jaan boojh kar chhora hai. Future work mein cache aa sakta hai.",
            "The phone has no offline copy. It shows that the server cannot be reached.",
        ),
        (
            "Future mein kya karoge?",
            "Offline cache, HTTPS, due date ki reminder, aur GPA scale ko department ke mutabiq badalne ka option.",
            "Abhi scale code mein fixed hai, officially kisi ek university ka rule nahi.",
            "Next would be an offline cache, HTTPS, reminders, and a configurable grade scale.",
        ),
        (
            "Primary key kya hai?",
            "Har table ki id, jo UUID string hai.",
            "Email pe unique index hai, is liye doosri dafa wahi email 409 deti hai.",
            "The primary key is a UUID string. Email also has a unique index.",
        ),
        (
            "Token body mein kyun nahi bhejte?",
            "Header mein bhejte hain, Authorization Bearer. URL mein token hota to logs mein chhap jata.",
            "Server us header ko padh kar JWT verify karta hai.",
            "The token travels in the Authorization header so it is not written into the URL.",
        ),
        (
            "Demo account data kahan se aata hai?",
            "Server start pe, agar users table khali ho, to seed khud courses, tasks, notes aur marks daal deta hai.",
            "Naya account banao to demo data nahi mit-ta. File delete karo to agli start pe seed dubara chalti hai.",
            "If the users table is empty at startup, the server inserts the demo student and sample rows.",
        ),
    ]
    for index, item in enumerate(questions, start=1):
        qa(document, index, *item)

    h(document, "12. Demo ka order, haath se")
    bullet(document, "Pehle server chalao: server folder, gradlew.bat run. Terminal band mat karna.")
    bullet(document, "Browser mein localhost:8741/api/health khol ke dikhao ke server zinda hai.")
    bullet(document, "Android Studio se android folder chalao. Emulator chip pe raho.")
    bullet(document, "Fill the demo account, Sign in.")
    bullet(document, "Home pe GPA 3.50 aur overdue dikhao.")
    bullet(document, "Ek course kholo. Ek task ka status Done karo. Ek note dikhao. Ek mark add karke Grades pe percentage badalta hua dikhao.")
    bullet(document, "Agar waqt ho: doosra account banao aur dikhao ke Ayesha ke courses nazar nahi aate.")
    p(document, "Atak jao to ye mat kehna ke mujhe nahi pata project kis ne banaya. Project aap submit kar rahe ho, is liye upar wale jawab apni zaban mein bolo.", italic=True, color=MUTED)

    h(document, "13. Jo cheez jaan boojh kar nahi hai")
    bullet(document, "Offline mode nahi.")
    bullet(document, "Push notification nahi.")
    bullet(document, "File attach nahi hoti.")
    bullet(document, "Admin ka alag login nahi. Sirf student hai.")
    bullet(document, "GPA scale official transcript nahi.")
    bullet(document, "HTTPS nahi, lab ke liye HTTP hai.")
    p(
        document,
        "In mein se koi bhi sawal aaye to pehle ye bolo ke ye scope se bahar hai, phir ek line mein batao ke baad mein kaise aayega. Chhupana nahi.",
        align="justify",
    )

    h(document, "14. Kal raat ko sirf ye dohrao")
    bullet(document, "40 second wala pehla jawab, bina dekhe.")
    bullet(document, "Teen dabbe: phone, server, SQLite.")
    bullet(document, "Password hash, token JWT, user id token se.")
    bullet(document, "GPA ka ek formula, aur ye ke khali course count nahi hota.")
    bullet(document, "401, 404, 409 ka farq.")
    bullet(document, "Demo email aur password.")
    bullet(document, "Do limitations: HTTP lab ke liye hai, offline nahi hai.")

    document.save(OUT)
    print(OUT)


if __name__ == "__main__":
    build()
