#!/usr/bin/env python3
"""Build the printable CampusDesk project report as a Word document."""

from pathlib import Path

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Inches, Pt, RGBColor
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
FIG = ROOT / "figures"
OUT = ROOT / "CampusDesk-Project-Report.docx"
FONT = "Times New Roman"
INK = RGBColor(0x1C, 0x19, 0x15)
SERIF = "/usr/share/fonts/truetype/liberation/LiberationSerif-Regular.ttf"
SERIF_BOLD = "/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf"


def font(size, bold=False):
    path = SERIF_BOLD if bold else SERIF
    return ImageFont.truetype(path, size)


def rounded(draw, box, fill, outline="#1C1915", width=3, radius=16):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def arrow(draw, x1, x2, y, color="#C4552A"):
    draw.line((x1, y, x2 - 12, y), fill=color, width=4)
    draw.polygon([(x2, y), (x2 - 16, y - 8), (x2 - 16, y + 8)], fill=color)


def save_architecture(path: Path):
    image = Image.new("RGB", (1600, 420), "white")
    draw = ImageDraw.Draw(image)
    title = font(32, True)
    body = font(22)
    small = font(18)
    boxes = [
        (40, 40, 460, 360, "#F6F1E7", "Android application", "Kotlin, Jetpack Compose\nViewModel and DataStore\nKtor HTTP client"),
        (580, 40, 1020, 360, "#F3E6DC", "Ktor server", "Sign-in and JWT\nValidation and rules\nGPA calculation"),
        (1140, 40, 1560, 360, "#E7EFE8", "SQLite database", "users, courses\nassignments, notes\ngrades"),
    ]
    for box in boxes:
        x1, y1, x2, y2, fill, heading, lines = box
        rounded(draw, (x1, y1, x2, y2), fill)
        draw.text((x1 + 28, y1 + 28), heading, fill="#1C1915", font=title)
        draw.multiline_text((x1 + 28, y1 + 100), lines, fill="#1C1915", font=body, spacing=10)
    arrow(draw, 460, 580, 190)
    arrow(draw, 1020, 1140, 190)
    draw.text((470, 130), "JSON + token", fill="#C4552A", font=small)
    draw.text((1030, 130), "SQL", fill="#1F6B4A", font=small)
    image.save(path)


def save_modules(path: Path):
    image = Image.new("RGB", (1600, 640), "white")
    draw = ImageDraw.Draw(image)
    heading = font(26, True)
    label = font(20)
    phone = [
        ("Sign in", "Account, server address"),
        ("Home", "Open work, overdue, GPA"),
        ("Courses", "Timetable entries"),
        ("Tasks", "Deadlines and status"),
        ("Notes", "Course notes or personal"),
        ("Grades", "Marks and the 4.0 scale"),
    ]
    x = 40
    for name, detail in phone:
        rounded(draw, (x, 20, x + 240, 170), "#F6F1E7")
        draw.text((x + 16, 44), name, fill="#1C1915", font=heading)
        draw.text((x + 16, 96), detail, fill="#6E675C", font=label)
        x += 258
    rounded(draw, (40, 210, 1560, 560), "#FFFBF4")
    draw.text((64, 230), "Server", fill="#C4552A", font=heading)
    services = [
        (80, "Auth", "Register, login,\nbcrypt, JWT"),
        (400, "Courses", "Create, edit,\ndelete with children"),
        (720, "Tasks and notes", "Deadlines, status,\noptional course"),
        (1080, "Grades", "Weighted percentage,\ncredit-hour GPA"),
    ]
    for left, name, detail in services:
        rounded(draw, (left, 300, left + 280, 510), "#F6F1E7")
        draw.text((left + 18, 324), name, fill="#1C1915", font=heading)
        draw.multiline_text((left + 18, 376), detail, fill="#1C1915", font=label, spacing=6)
    image.save(path)


def set_run_font(run, size=12, bold=False, italic=False, color=INK, name=FONT):
    run.font.name = name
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
        rfonts.set(qn(attr), name)


def shade_cell(cell, hex_color):
    tc = cell._tePr if hasattr(cell, "_tePr") else cell._tc
    tc_pr = tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), hex_color)
    shd.set(qn("w:val"), "clear")
    tc_pr.append(shd)


def set_cell_border(cell):
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    borders = OxmlElement("w:tcBorders")
    for edge in ("top", "left", "bottom", "right"):
        element = OxmlElement(f"w:{edge}")
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), "4")
        element.set(qn("w:color"), "1C1915")
        borders.append(element)
    tc_pr.append(borders)


def prevent_row_split(row):
    tr = row._tr
    tr_pr = tr.get_or_add_trPr()
    cant = OxmlElement("w:cantSplit")
    tr_pr.append(cant)


def add_page_field(paragraph):
    run = paragraph.add_run()
    set_run_font(run, 10, color=RGBColor(0x6E, 0x67, 0x5C))
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = " PAGE "
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    run._r.append(begin)
    run._r.append(instr)
    run._r.append(separate)
    run._r.append(end)


def add_toc(paragraph):
    run = paragraph.add_run()
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = r' TOC \o "1-2" \h \z \u '
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    placeholder = OxmlElement("w:t")
    placeholder.text = "Open this file in Microsoft Word, click here, and press F9 to fill the page numbers."
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    run._r.append(begin)
    run._r.append(instr)
    run._r.append(separate)
    run._r.append(placeholder)
    run._r.append(end)
    set_run_font(run, 12, italic=True)


def configure_styles(document):
    normal = document.styles["Normal"]
    normal.font.name = FONT
    normal.font.size = Pt(12)
    normal.font.color.rgb = INK
    pf = normal.paragraph_format
    pf.line_spacing = 1.5
    pf.space_after = Pt(8)
    rpr = normal.element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    for attr in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rfonts.set(qn(attr), FONT)
    for style_name, size in (("Heading 1", 16), ("Heading 2", 14), ("Heading 3", 12)):
        style = document.styles[style_name]
        style.font.name = FONT
        style.font.size = Pt(size)
        style.font.bold = True
        style.font.color.rgb = INK
        style.paragraph_format.space_before = Pt(16)
        style.paragraph_format.space_after = Pt(8)
        style.paragraph_format.line_spacing = 1.15


def paragraph(document, text, size=12, bold=False, italic=False, align="justify", space_before=0, space_after=8, first_line=0):
    p = document.add_paragraph()
    alignment = {
        "justify": WD_ALIGN_PARAGRAPH.JUSTIFY,
        "center": WD_ALIGN_PARAGRAPH.CENTER,
        "left": WD_ALIGN_PARAGRAPH.LEFT,
        "right": WD_ALIGN_PARAGRAPH.RIGHT,
    }[align]
    p.alignment = alignment
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.space_after = Pt(space_after)
    p.paragraph_format.line_spacing = 1.5
    if first_line:
        p.paragraph_format.first_line_indent = Cm(first_line)
    run = p.add_run(text)
    set_run_font(run, size, bold, italic)
    return p


def heading(document, text, level=1):
    p = document.add_heading(text, level=level)
    for run in p.runs:
        set_run_font(run, 16 if level == 1 else 14 if level == 2 else 12, bold=True)
    p.paragraph_format.line_spacing = 1.15
    return p


def front_heading(document, text):
    return paragraph(document, text, size=16, bold=True, align="left", space_before=6, space_after=8)


def bullet(document, text, level=0):
    p = document.add_paragraph(style="List Bullet")
    p.clear()
    p.paragraph_format.left_indent = Cm(1.25 + level * 0.75)
    p.paragraph_format.line_spacing = 1.15
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run(text)
    set_run_font(run, 12)
    return p


def caption(document, text):
    return paragraph(document, text, size=11, italic=True, align="center", space_before=4, space_after=12)


def add_table(document, headers, rows, widths=None):
    table = document.add_table(rows=1 + len(rows), cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    for index, header in enumerate(headers):
        cell = table.rows[0].cells[index]
        cell.text = ""
        p = cell.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        p.paragraph_format.line_spacing = 1.0
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.space_before = Pt(0)
        run = p.add_run(header)
        set_run_font(run, 11, bold=True, color=RGBColor(0xF6, 0xF1, 0xE7))
        shade_cell(cell, "1C1915")
        set_cell_border(cell)
    for r_index, row in enumerate(rows):
        for c_index, value in enumerate(row):
            cell = table.rows[r_index + 1].cells[c_index]
            cell.text = ""
            p = cell.paragraphs[0]
            p.paragraph_format.line_spacing = 1.0
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.space_before = Pt(0)
            run = p.add_run(str(value))
            set_run_font(run, 11)
            if r_index % 2 == 1:
                shade_cell(cell, "F6F1E7")
            set_cell_border(cell)
        prevent_row_split(table.rows[r_index + 1])
    prevent_row_split(table.rows[0])
    if widths:
        for row in table.rows:
            for cell, width in zip(row.cells, widths):
                cell.width = Inches(width)
    document.add_paragraph().paragraph_format.space_after = Pt(6)
    return table


def header_footer(section, show_header):
    section.top_margin = Inches(1)
    section.bottom_margin = Inches(0.9)
    section.left_margin = Inches(1.15)
    section.right_margin = Inches(1)
    section.page_width = Cm(21.0)
    section.page_height = Cm(29.7)
    section.header.is_linked_to_previous = False
    section.footer.is_linked_to_previous = False
    header = section.header.paragraphs[0]
    header.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    if show_header:
        run = header.add_run("CampusDesk  ·  Project report")
        set_run_font(run, 10, italic=True, color=RGBColor(0x6E, 0x67, 0x5C))
    footer = section.footer.paragraphs[0]
    footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
    if show_header:
        add_page_field(footer)
    else:
        footer.text = ""


def build():
    FIG.mkdir(parents=True, exist_ok=True)
    architecture = FIG / "architecture.png"
    modules = FIG / "modules.png"
    save_architecture(architecture)
    save_modules(modules)

    document = Document()
    configure_styles(document)
    core = document.core_properties
    core.author = "Muhammad Tayyab"
    core.title = "CampusDesk: Project Report"
    core.subject = "Android and server project for semester coursework"
    core.category = "University project report"

    header_footer(document.sections[0], show_header=False)

    paragraph(document, "UNIVERSITY OF HARIPUR", 18, True, align="center", space_before=36, space_after=2)
    paragraph(document, "Department of ______________________________", 13, align="center", space_after=18)
    paragraph(document, "PROJECT REPORT", 12, True, align="center", space_after=10)
    paragraph(document, "CampusDesk", 28, True, align="center", space_before=12, space_after=4)
    paragraph(
        document,
        "A mobile application and server for managing courses,\ndeadlines, notes, and a semester GPA",
        13,
        italic=True,
        align="center",
        space_after=16,
    )
    paragraph(
        document,
        "Submitted in partial fulfilment of the requirements of the degree programme",
        12,
        align="center",
        space_after=2,
    )
    paragraph(document, "Degree: ________________________________", 12, align="center", space_after=18)
    paragraph(document, "Submitted by", 12, italic=True, align="center", space_after=2)
    paragraph(document, "Muhammad Tayyab", 16, True, align="center", space_after=2)
    paragraph(document, "Roll No. ____________________", 12, align="center", space_after=0)
    paragraph(document, "Registration No. ____________________", 12, align="center", space_after=14)
    paragraph(document, "Supervised by", 12, italic=True, align="center", space_after=2)
    paragraph(document, "________________________________", 12, align="center", space_after=0)
    paragraph(document, "________________________________", 12, align="center", space_after=16)
    paragraph(document, "Session: ____________________", 12, align="center")
    paragraph(document, "December 2026", 12, align="center", space_before=8)

    document.add_page_break()
    front_heading(document, "Declaration")
    paragraph(
        document,
        "I, Muhammad Tayyab, declare that this report, CampusDesk, describes the project submitted by me to the department named on the cover. The design, the program, and the tests reported here belong to this submission. I have not presented the same report for another award. Where a published source is used, it is listed in the references.",
    )
    paragraph(document, "Signature of the student: ______________________________", space_before=18)
    paragraph(document, "Date: ______________________________")
    paragraph(document, "Signature of the supervisor: ______________________________", space_before=12)
    paragraph(document, "Date: ______________________________")

    front_heading(document, "Acknowledgement")
    paragraph(
        document,
        "I thank my supervisor for the time given to this work, and the department for the chance to submit a complete application rather than a paper design. The mistakes that remain are mine.",
    )

    front_heading(document, "Abstract")
    paragraph(
        document,
        "CampusDesk is a semester desk for one student. The phone application, written in Kotlin with Jetpack Compose, lets the student sign in, keep a list of courses, record assignments with due dates, file notes, and enter marks. A Kotlin server, written with Ktor, checks every request and stores the rows in a SQLite file. Passwords are stored as bcrypt hashes. After sign-in the phone sends a signed token, and the server uses that token to decide which rows the student may see.",
    )
    paragraph(
        document,
        "The grade screen does more than list marks. For each course it computes a weighted percentage, maps that percentage onto a published 4.0 band, and then combines the courses by credit hours. A course with no marks is left out, so an empty course does not pull the average down to zero. The same rules are covered by automated tests on the server. A demonstration account is created the first time the server starts, so a teacher can sign in without typing a new timetable.",
    )
    paragraph(document, "Keywords: Android, Kotlin, Ktor, SQLite, JWT, GPA, coursework.", italic=True)

    front_heading(document, "Contents")
    paragraph(
        document,
        "Microsoft Word fills the page numbers when the file is opened. If the list below is still a note, click it and press F9, then choose Update entire table.",
        italic=True,
        size=11,
    )
    add_toc(document.add_paragraph())

    body = document.add_section()
    header_footer(body, show_header=True)
    # Restart page numbers at 1 for the chapters.
    pg = OxmlElement("w:pgNumType")
    pg.set(qn("w:start"), "1")
    body._sectPr.append(pg)

    heading(document, "Chapter 1. Introduction", 1)
    heading(document, "1.1 Background", 2)
    paragraph(
        document,
        "A student in the middle of a semester usually keeps the same facts in three places. The timetable is in one note. Deadlines arrive in a chat. Marks sit in a spreadsheet, or they are not written down until the result appears. None of those places can answer a simple question: what is due this week, and where does the semester stand if the marks entered so far are all that will count.",
    )
    paragraph(
        document,
        "CampusDesk is a small answer to that question. It is not a university portal, and it does not replace an official transcript. It is one account, one phone, and one server file, built so that the student can explain every step from the button on the screen to the row in the database.",
    )
    heading(document, "1.2 Problem statement", 2)
    paragraph(
        document,
        "Coursework information is split across tools that do not know each other. A notes application does not know that a quiz is worth 10 percent of a course. A spreadsheet of marks does not know that the lab report is due tomorrow. A student cannot ask one program for the open work, the overdue work, and a credit-weighted GPA of the marks entered so far. The project set out to provide that program, with the phone as the front end and a server as the place where the data and the rules live.",
    )
    heading(document, "1.3 Objectives", 2)
    bullet(document, "Allow a student to register and sign in, and to keep later requests tied to that account.")
    bullet(document, "Let the student create, read, update, and delete courses, assignments, notes, and marks.")
    bullet(document, "Compute a semester GPA from the marks that have actually been entered.")
    bullet(document, "Stop one student from reading or changing another student's rows.")
    bullet(document, "Provide a demonstration account so the system can be shown without a long setup.")
    heading(document, "1.4 Scope", 2)
    paragraph(
        document,
        "The system covers one semester for one signed-in student. A course has a code, a title, an instructor, credit hours, and a colour. An assignment belongs to a course and has a due instant, a priority, and a status of to do, in progress, or done. A note may belong to a course or may be personal. A grade item has a score, a maximum, and a weight. The server is the source of truth. The phone does not keep its own copy of the tables.",
    )
    heading(document, "1.5 Limitations", 2)
    bullet(document, "The phone needs the server to be running. There is no offline cache.")
    bullet(document, "The link from the phone to a lab computer is plain HTTP, so that the project can be shown without a certificate. A public deployment would use HTTPS and would turn cleartext off.")
    bullet(document, "The 4.0 bands are a teaching scale written into the program. They are not the official transcript rule of a particular university.")
    bullet(document, "There are no push reminders and no file attachments.")

    heading(document, "Chapter 2. Requirements", 1)
    heading(document, "2.1 Users", 2)
    paragraph(
        document,
        "The only role is the student. There is no separate administrator. The first start of the server inserts a demonstration student so that a supervisor can open the application immediately. Any other person can register. Two accounts never share rows.",
    )
    heading(document, "2.2 Functional requirements", 2)
    add_table(
        document,
        ["ID", "Requirement"],
        [
            ["FR1", "A new student can register with name, email, password, programme, and semester."],
            ["FR2", "A student can sign in and can sign out. Sign-out forgets the token on the phone."],
            ["FR3", "The student can add, edit, and delete a course. Deleting a course removes its tasks, notes, and marks."],
            ["FR4", "The student can add, edit, and delete an assignment, and can change only its status."],
            ["FR5", "The student can file a note under a course or as a personal note, and can search notes on the phone."],
            ["FR6", "The student can enter, edit, and delete marks against a course."],
            ["FR7", "The home screen shows open tasks, overdue tasks, finished tasks, and the semester GPA."],
            ["FR8", "The grades screen shows each course percentage, the points, and the band table used."],
            ["FR9", "The student can edit name, programme, and semester. The email does not change."],
        ],
    )
    caption(document, "Table 1. Functional requirements.")
    heading(document, "2.3 Non-functional requirements", 2)
    bullet(document, "Passwords are never stored in clear text. The hash uses bcrypt at cost 12.")
    bullet(document, "Every row read or written after sign-in is filtered by the user id inside the token, not by an id sent in the body alone.")
    bullet(document, "Invalid input returns a short sentence the phone can show, not a stack trace.")
    bullet(document, "The server is one process and one SQLite file, so it can run on a laboratory computer without a separate database install.")
    bullet(document, "The phone supports Android 8.0 and newer, because the date code uses java.time.")
    heading(document, "2.4 Tools", 2)
    add_table(
        document,
        ["Part", "Choice", "Reason"],
        [
            ["Phone UI", "Kotlin, Jetpack Compose, Material 3", "The same language as the server, with a current Android toolkit."],
            ["Phone state", "ViewModel, Navigation, DataStore", "The token survives a restart of the application."],
            ["HTTP", "Ktor on both sides", "One JSON style for requests and responses."],
            ["Database", "SQLite through JetBrains Exposed", "A single file. No database server to install."],
            ["Password", "bcrypt, cost 12", "A slow hash, suitable for a password."],
            ["Session", "HMAC JWT, seven days, claim uid", "The server does not keep a session table."],
            ["Build", "Gradle", "Standard for both the Android app and the server."],
        ],
    )
    caption(document, "Table 2. Tools used in the project.")

    heading(document, "Chapter 3. System design", 1)
    heading(document, "3.1 Architecture", 2)
    paragraph(
        document,
        "The phone draws the screens and sends JSON. The server checks the token, validates the fields, applies the grade rules, and reads or writes SQLite. Figure 1 shows that split. The phone is replaceable: any client that speaks the same JSON can use the server. The rules do not live in the phone, so two clients cannot disagree about the GPA.",
    )
    document.add_picture(str(architecture), width=Inches(6.3))
    document.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    caption(document, "Figure 1. Phone, server, and database.")
    heading(document, "3.2 Modules", 2)
    paragraph(
        document,
        "On the phone, each main area is a screen with its own view model. The view model calls one repository. The repository is the only place that knows the server address and the token. On the server, routes are thin: they read the JSON, take the user id from the token, and call a service. The service is the only place that talks to the tables. Figure 2 names those pieces.",
    )
    document.add_picture(str(modules), width=Inches(6.3))
    document.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    caption(document, "Figure 2. Phone screens and server modules.")
    heading(document, "3.3 Database design", 2)
    paragraph(
        document,
        "There are five tables. Identifiers are random UUID strings, generated by the server, so the phone cannot choose another student's id. The email column is unique. A note may have no course. The other child tables always have a course. The database does not enforce foreign keys. When a course is deleted, the service deletes that course's assignments, notes, and grades in the same transaction. That choice keeps the SQLite file simple and makes the cascade visible in the program.",
    )
    add_table(
        document,
        ["Table", "Important columns"],
        [
            ["users", "id, name, email, password hash, programme, semester"],
            ["courses", "id, user id, code, title, instructor, credit hours, colour"],
            ["assignments", "id, user id, course id, title, details, due instant, priority, status"],
            ["notes", "id, user id, course id (may be empty), title, body, updated instant"],
            ["grades", "id, user id, course id, title, score, maximum, weight"],
        ],
    )
    caption(document, "Table 3. Tables in the SQLite file.")
    heading(document, "3.4 API design", 2)
    paragraph(
        document,
        "Health and the two sign-in routes are open. Every other route requires the header Authorization: Bearer, followed by the token. A missing or expired token is status 401. A course, task, note, or mark that belongs to someone else is status 404, the same answer as a missing id, so the server does not reveal that the row exists. Create routes return 201. Delete routes return 204 and an empty body. Errors are JSON of the form {\"error\": \"a sentence\"}.",
    )
    add_table(
        document,
        ["Method", "Path", "Purpose"],
        [
            ["GET", "/api/health", "The server is up."],
            ["POST", "/api/auth/register", "Create an account and return a token."],
            ["POST", "/api/auth/login", "Check the password and return a token."],
            ["GET, PUT", "/api/me", "Read or update the profile."],
            ["GET", "/api/dashboard", "Counts, GPA, and the next deadlines."],
            ["GET, POST", "/api/courses", "List courses, or create one."],
            ["GET, PUT, DELETE", "/api/courses/{id}", "One course. Delete removes its children."],
            ["GET, POST", "/api/assignments", "List or create tasks."],
            ["PATCH", "/api/assignments/{id}/status", "Change only the status."],
            ["GET, POST", "/api/notes", "List or create notes. The course may be empty."],
            ["GET", "/api/grades/summary", "Percentages, points, GPA, and the band table."],
            ["GET, POST", "/api/grades", "List or create marks."],
        ],
    )
    caption(document, "Table 4. Main routes. Update and delete exist for tasks, notes, and marks as well.")
    heading(document, "3.5 GPA design", 2)
    paragraph(
        document,
        "A mark has a score, a maximum, and a weight. The weight is that item's share of the course. A quiz might be 10 and a midterm 30. The course percentage is the weighted average:",
    )
    paragraph(document, "percentage = sum( (score / maximum) × weight ) / sum(weight) × 100", align="center", italic=True)
    paragraph(
        document,
        "The percentage is rounded to two decimal places and then placed on the band in Table 5. The semester GPA is the credit-hour weighted mean of those points, also rounded to two decimal places. A course with no marks is omitted. The server rejects a score outside 0 and the maximum, a maximum that is not positive, and a weight outside 0 and 100. The phone shows the band table that the server returns, so the screen cannot drift away from the code.",
    )
    add_table(
        document,
        ["Course percentage", "Points"],
        [
            ["85 and above", "4.0"],
            ["80 to 84.99", "3.7"],
            ["75 to 79.99", "3.3"],
            ["70 to 74.99", "3.0"],
            ["65 to 69.99", "2.7"],
            ["60 to 64.99", "2.3"],
            ["55 to 59.99", "2.0"],
            ["50 to 54.99", "1.0"],
            ["Below 50", "0.0"],
        ],
    )
    caption(document, "Table 5. Teaching scale used by CampusDesk. It is not an official transcript scale.")
    heading(document, "3.6 Security design", 2)
    bullet(document, "The password check and the missing-account check return the same sentence, so the form does not reveal which emails are registered.")
    bullet(document, "Email is stored in lower case, so Sara@Uni.edu and sara@uni.edu are one account.")
    bullet(document, "The token is an HMAC-SHA256 JWT. It carries the user id and an expiry of seven days. The server checks the signature and the expiry before it reads a claim.")
    bullet(document, "The development signing secret is in the source so the project runs out of the box. The environment variable JWT_SECRET replaces it.")
    bullet(document, "Cleartext HTTP is allowed in the Android manifest on purpose, and the report states that limit in section 1.5.")

    heading(document, "Chapter 4. Implementation", 1)
    heading(document, "4.1 Server", 2)
    paragraph(
        document,
        "The server is a Gradle project in the server directory. The main class starts an embedded Netty server on port 8741 and on every network interface, so a phone on the same network can reach it. The database file is server/data/campusdesk.db. If the users table is empty, the server inserts the demonstration account and then prints the address and the demonstration password. Routes, status pages, and CORS are installed in one application module. The service layer performs validation and the SQL. Automated tests use a temporary database file, so they do not touch the demonstration file.",
    )
    heading(document, "4.2 Android application", 2)
    paragraph(
        document,
        "The application lives in the android directory. The package name is app.campusdesk. The minimum SDK is 26 and the target SDK is 35. One activity hosts a navigation graph. A DataStore preference file holds the token, the student's name, and the server address. The address can be the emulator address 10.0.2.2, the USB-reverse address 127.0.0.1, or a typed LAN address. The repository turns a failed connection into the sentence \"Cannot reach the server,\" and it clears the token if the server answers 401.",
    )
    paragraph(
        document,
        "Dates are stored as UTC instants. The Material date picker speaks in UTC midnights, which is a common source of an off-by-one day in Pakistan. The phone converts the picked calendar day in UTC and then applies the local hour, so 5 May at 17:00 in Asia/Karachi is stored as 12:00 UTC and shown back as the same local day. A unit test locks that conversion.",
    )
    heading(document, "4.3 Screens", 2)
    add_table(
        document,
        ["Screen", "What the student can do"],
        [
            ["Sign in", "Choose the server, register, sign in, or fill the demonstration account."],
            ["Home", "See the greeting, three counts, the GPA, and the next open deadlines."],
            ["Courses", "Add or open a course. A course opens onto its tasks, notes, and marks."],
            ["Tasks", "Filter open, overdue, done, or all. Tap the status to move it forward."],
            ["Notes", "Search, and file a note under a course or as a personal note."],
            ["Grades", "See the GPA, the scale, and each course. Add or edit a mark."],
            ["Profile", "Change name, programme, and semester, or sign out."],
        ],
    )
    caption(document, "Table 6. Screens in the Android application.")
    heading(document, "4.4 Demonstration data", 2)
    paragraph(
        document,
        "The demonstration student is Ayesha Khan, in BS Computer Science, semester 5. The email is demo@campusdesk.app and the password is demo1234. Four courses are inserted: Data Structures, Operating Systems, Database Systems, and Discrete Mathematics, each of three credit hours. Five tasks are inserted, including one that is already overdue and one that is finished. Three notes are inserted, one of them personal. The marks are chosen so that the credit-weighted GPA is 3.50. Registering another account does not delete this data. Deleting the database file and starting the server again inserts it once more.",
    )

    heading(document, "Chapter 5. Testing", 1)
    heading(document, "5.1 Approach", 2)
    paragraph(
        document,
        "The server tests start the real routes against a fresh SQLite file. They do not mock the database. The grade bands are also tested without HTTP, so a wrong boundary fails even if the route is never called. The phone's date helper is tested on the Java virtual machine with the Asia/Karachi zone and a fixed instant. The Android project is compiled to a debug package. The running server was also called with the demonstration login, and the dashboard returned four courses, one overdue task, and a GPA of 3.50.",
    )
    heading(document, "5.2 Results", 2)
    add_table(
        document,
        ["Test", "What was checked", "Result"],
        [
            ["Register and profile", "A new account returns a token. The email is stored in lower case.", "Pass"],
            ["Wrong password", "The answer is 401, and it does not say which field was wrong.", "Pass"],
            ["Duplicate email", "A second registration with the same email is 409.", "Pass"],
            ["Short password", "Fewer than six characters is rejected.", "Pass"],
            ["Isolation", "Student B cannot read or delete student A's course.", "Pass"],
            ["GPA of one mark", "90 out of 100, weight 100, is a course at 4.0.", "Pass"],
            ["Cascade", "Deleting a course removes its tasks, notes, and marks.", "Pass"],
            ["Bands", "The edges 85, 84.99, 50, and 49.99 map to 4.0, 3.7, 1.0, and 0.0.", "Pass"],
            ["Demonstration account", "Login works. The desk has four courses and a GPA of 3.50.", "Pass"],
            ["Karachi dates", "A fixed instant is labelled Today, Tomorrow, or Yesterday correctly.", "Pass"],
            ["Android build", "The debug package compiles.", "Pass"],
        ],
    )
    caption(document, "Table 7. Tests run for this submission.")
    heading(document, "5.3 How to demonstrate the project", 2)
    bullet(document, "On the computer, open the server folder and run gradlew run. On Windows the command is gradlew.bat run.")
    bullet(document, "Open the android folder in Android Studio and run the application on an emulator.")
    bullet(document, "Leave the server chip on Emulator. Tap Fill the demo account, then Sign in.")
    bullet(document, "Show the home screen, open a course, mark a task done, add a note, and add a mark. Return to Grades and show that the percentage moved.")
    bullet(document, "Register a second account and show that the first account's courses are not visible.")
    paragraph(
        document,
        "A phone plugged in by USB can be used instead of an emulator. The command adb reverse tcp:8741 tcp:8741 makes the phone's localhost point at the computer, and the USB phone chip in the application uses that address. A phone on the same Wi-Fi can use the computer's LAN address, typed in the Custom field.",
    )

    heading(document, "Chapter 6. Conclusion", 1)
    paragraph(
        document,
        "CampusDesk meets the objectives in section 1.3. A student can sign in, keep the four kinds of record, and see a GPA that follows a written rule. Another student cannot see those records. The demonstration account lets a supervisor walk the same path without preparing data. The work that was left out is stated in section 1.5 rather than hidden: there is no offline mode, the laboratory link is HTTP, and the grade scale is a teaching scale.",
    )
    heading(document, "6.1 Future work", 2)
    bullet(document, "A local cache, so the last fetched desk remains readable when the server is down.")
    bullet(document, "HTTPS, and removal of the cleartext permission, before any use outside a laboratory.")
    bullet(document, "A reminder on the phone for tasks that are due within a day.")
    bullet(document, "A setting for the band table, so a department can match its own transcript rule without changing the formula.")

    heading(document, "References", 1)
    refs = [
        "Android Open Source Project. Jetpack Compose. https://developer.android.com/jetpack/compose",
        "JetBrains. Ktor documentation. https://ktor.io/docs/",
        "JetBrains. Exposed documentation. https://www.jetbrains.com/help/exposed/",
        "Jones, M., Bradley, J., and Sakimura, N. JSON Web Token (JWT). RFC 7519, 2015.",
        "Provos, N., and Mazières, D. A Future-Adaptable Password Scheme. Proceedings of the USENIX Annual Technical Conference, 1999.",
        "SQLite Consortium. SQLite documentation. https://www.sqlite.org/docs.html",
        "Fielding, R. Architectural Styles and the Design of Network-based Software Architectures. Doctoral dissertation, University of California, Irvine, 2000.",
    ]
    for index, ref in enumerate(refs, start=1):
        paragraph(document, f"[{index}]  {ref}", align="left", space_after=6)

    heading(document, "Appendix A. What to hand to the supervisor", 1)
    bullet(document, "This report, printed after the cover blanks have been filled in.")
    bullet(document, "The repository address: https://github.com/codewithtayyab1/campusdesk")
    bullet(document, "A short demonstration, using the steps in section 5.3.")
    paragraph(
        document,
        "The source is the android folder and the server folder. The file README.md at the root repeats the run commands. The demonstration password is printed by the server when it creates the account. It is a classroom password, not a private one.",
    )
    heading(document, "Appendix B. Run commands", 1)
    paragraph(document, "Server, from the server folder:", align="left", space_after=2)
    paragraph(document, "Windows:    gradlew.bat run", align="left", space_after=2)
    paragraph(document, "macOS or Linux:    ./gradlew run", align="left")
    paragraph(document, "The API listens on port 8741. Optional variables are PORT, DB_PATH, and JWT_SECRET.", align="left")
    paragraph(
        document,
        "Android Studio should open the android folder, not the repository root. The emulator chip expects the server on the same computer. JDK 17 or 21 is enough for the server.",
        align="left",
    )

    settings = document.settings.element
    update = OxmlElement("w:updateFields")
    update.set(qn("w:val"), "true")
    settings.append(update)

    document.save(OUT)
    print(OUT)


if __name__ == "__main__":
    build()
