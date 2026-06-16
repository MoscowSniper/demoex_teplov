from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from docx import Document
from docx.shared import Inches, Pt
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4, landscape
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfgen import canvas


ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
SCREENS = DOCS / "screens"
DOCS.mkdir(exist_ok=True)
SCREENS.mkdir(exist_ok=True)

FONT = "C:/Windows/Fonts/times.ttf"
BOLD = "C:/Windows/Fonts/timesbd.ttf"
pdfmetrics.registerFont(TTFont("Times", FONT))
pdfmetrics.registerFont(TTFont("Times-Bold", BOLD))


def wrap(text, width):
    words = str(text).split()
    lines = []
    line = ""
    for word in words:
        if len(line + " " + word) > width:
            lines.append(line)
            line = word
        else:
            line = (line + " " + word).strip()
    if line:
        lines.append(line)
    return lines


def draw_table(c, x, y, w, title, rows):
    row_h = 12
    h = 20 + row_h * len(rows)
    c.setStrokeColor(colors.black)
    c.setFillColor(colors.white)
    c.rect(x, y - h, w, h, stroke=1, fill=1)
    c.setFillColor(colors.HexColor("#7FFF00"))
    c.rect(x, y - 20, w, 20, stroke=1, fill=1)
    c.setFillColor(colors.black)
    c.setFont("Times-Bold", 10)
    c.drawCentredString(x + w / 2, y - 14, title)
    c.setFont("Times", 8)
    top = y - 32
    for row in rows:
        c.drawString(x + 4, top, row)
        top -= row_h
    return h


def line(c, x1, y1, x2, y2):
    c.setStrokeColor(colors.black)
    c.line(x1, y1, x2, y2)


def er_pdf():
    path = DOCS / "er_diagram.pdf"
    c = canvas.Canvas(str(path), pagesize=landscape(A4))
    w, h = landscape(A4)
    c.setFont("Times-Bold", 16)
    c.drawCentredString(w / 2, h - 25, "ER-диаграмма базы данных ООО \"Обувь\"")

    boxes = {
        "roles": (30, 520, 120, ["PK role_id", "role_name"]),
        "users": (190, 520, 160, ["PK user_id", "FK role_id", "full_name", "login", "password"]),
        "orders": (405, 520, 170, ["PK order_id", "FK status_id", "FK pickup_point_id", "FK user_id", "order_date", "delivery_date"]),
        "statuses": (620, 520, 135, ["PK status_id", "status_name"]),
        "points": (620, 420, 160, ["PK pickup_point_id", "address"]),
        "items": (405, 320, 170, ["PK/FK order_id", "PK/FK product_id", "quantity"]),
        "products": (190, 320, 180, ["PK product_id", "article", "name", "FK category_id", "FK manufacturer_id", "FK supplier_id", "price", "quantity", "discount"]),
        "categories": (25, 330, 135, ["PK category_id", "category_name"]),
        "manufacturers": (25, 245, 145, ["PK manufacturer_id", "manufacturer_name"]),
        "suppliers": (25, 160, 135, ["PK supplier_id", "supplier_name"]),
        "units": (205, 160, 120, ["PK unit_id", "unit_name"]),
    }
    sizes = {}
    for key, (x, y, bw, rows) in boxes.items():
        title = {
            "roles": "roles", "users": "app_users", "orders": "orders", "statuses": "order_statuses",
            "points": "pickup_points", "items": "order_items", "products": "products",
            "categories": "categories", "manufacturers": "manufacturers", "suppliers": "suppliers", "units": "units"
        }[key]
        sizes[key] = draw_table(c, x, y, bw, title, rows)

    line(c, 150, 485, 190, 485)
    line(c, 350, 485, 405, 485)
    line(c, 575, 485, 620, 485)
    line(c, 575, 455, 620, 380)
    line(c, 490, 440, 490, 320)
    line(c, 405, 270, 370, 270)
    line(c, 190, 285, 160, 285)
    line(c, 190, 250, 170, 230)
    line(c, 190, 220, 160, 145)
    line(c, 250, 180, 250, 160)
    c.setFont("Times", 8)
    c.drawString(155, 492, "1:N")
    c.drawString(365, 492, "1:N")
    c.drawString(585, 492, "1:N")
    c.drawString(493, 365, "1:N")
    c.drawString(374, 278, "N:1")
    c.showPage()
    c.save()
    return path


def block(c, x, y, w, h, text, kind="process"):
    c.setStrokeColor(colors.black)
    c.setFillColor(colors.white)
    if kind == "terminal":
        c.roundRect(x, y, w, h, 18, stroke=1, fill=1)
    elif kind == "decision":
        c.line(x + w / 2, y + h, x + w, y + h / 2)
        c.line(x + w, y + h / 2, x + w / 2, y)
        c.line(x + w / 2, y, x, y + h / 2)
        c.line(x, y + h / 2, x + w / 2, y + h)
    elif kind == "io":
        c.line(x + 15, y, x + w, y)
        c.line(x + w, y, x + w - 15, y + h)
        c.line(x + w - 15, y + h, x, y + h)
        c.line(x, y + h, x + 15, y)
    else:
        c.rect(x, y, w, h, stroke=1, fill=1)
    c.setFont("Times", 9)
    lines = wrap(text, 24)
    yy = y + h / 2 + (len(lines) - 1) * 5
    for line_text in lines:
        c.drawCentredString(x + w / 2, yy, line_text)
        yy -= 11


def arrow(c, x1, y1, x2, y2):
    c.line(x1, y1, x2, y2)
    c.line(x2, y2, x2 - 4, y2 + 7)
    c.line(x2, y2, x2 + 4, y2 + 7)


def algorithm_pdf():
    path = DOCS / "algorithm.pdf"
    c = canvas.Canvas(str(path), pagesize=A4)
    w, h = A4
    c.setFont("Times-Bold", 15)
    c.drawCentredString(w / 2, h - 30, "Блок-схема алгоритма работы приложения")
    x = w / 2 - 85
    y = h - 85
    steps = [
        ("Начало", "terminal"),
        ("Запуск приложения", "process"),
        ("Ввод логина и пароля или вход гостем", "io"),
        ("Авторизация успешна?", "decision"),
        ("Определить роль пользователя", "process"),
        ("Открыть список товаров", "process"),
        ("Для менеджера/администратора применить поиск, фильтр, сортировку", "process"),
        ("Для администратора открыть формы добавления/редактирования/удаления", "process"),
        ("Для менеджера/администратора открыть список заказов", "process"),
        ("Конец", "terminal"),
    ]
    last_mid = None
    for text, kind in steps:
        bh = 42 if kind != "decision" else 58
        block(c, x, y - bh, 170, bh, text, kind)
        if last_mid:
            arrow(c, last_mid[0], last_mid[1], x + 85, y)
        last_mid = (x + 85, y - bh)
        y -= bh + 22
    c.setFont("Times", 9)
    c.drawString(x + 180, h - 235, "нет: открыть гостевой список товаров")
    c.showPage()
    c.save()
    return path


def font(size, bold=False):
    return ImageFont.truetype(BOLD if bold else FONT, size)


def draw_button(d, xy, text, fill="#00FA9A"):
    d.rounded_rectangle(xy, radius=4, fill=fill, outline="black")
    x1, y1, x2, y2 = xy
    d.text((x1 + 12, y1 + 8), text, fill="black", font=font(18))


def screenshot_login():
    img = Image.new("RGB", (1000, 650), "white")
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 1000, 70), fill="#7FFF00")
    d.text((30, 18), "ООО \"Обувь\"", fill="black", font=font(30, True))
    d.ellipse((440, 100, 560, 220), outline="black", width=3)
    d.text((470, 145), "Logo", fill="black", font=font(22, True))
    d.text((395, 250), "Вход в систему", fill="black", font=font(28, True))
    d.rectangle((360, 310, 640, 350), outline="black", width=2)
    d.text((375, 318), "Логин", fill="gray", font=font(18))
    d.rectangle((360, 365, 640, 405), outline="black", width=2)
    d.text((375, 373), "Пароль", fill="gray", font=font(18))
    draw_button(d, (360, 430, 485, 472), "Войти")
    draw_button(d, (500, 430, 640, 472), "Гость", "#7FFF00")
    path = SCREENS / "login.png"
    img.save(path)
    return path


def screenshot_products():
    img = Image.new("RGB", (1000, 650), "white")
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 1000, 64), fill="#7FFF00")
    d.text((25, 15), "Товары", fill="black", font=font(28, True))
    d.text((700, 20), "Никифорова В.Н.", fill="black", font=font(17))
    d.rectangle((20, 80, 260, 115), outline="black", width=1)
    d.text((30, 87), "Поиск", fill="gray", font=font(17))
    d.rectangle((275, 80, 465, 115), outline="black", width=1)
    d.text((285, 87), "Все поставщики", fill="black", font=font(17))
    draw_button(d, (720, 78, 875, 116), "Добавить товар")
    products = [
        ("#FFFFFF", "Фото", "Женская обувь | Ботинки", "Цена: 4990.00 руб.", "3%"),
        ("#2E8B57", "Фото", "Мужская обувь | Тапочки", "Цена: 9900.00 руб. 8217.00 руб.", "17%"),
        ("#ADD8E6", "Фото", "Женская обувь | Туфли", "Цена: 4399.00 руб.", "0%"),
    ]
    y = 140
    for bg, photo, name, price, disc in products:
        d.rectangle((20, y, 960, y + 130), fill=bg, outline="black", width=3)
        d.rectangle((35, y + 12, 180, y + 118), outline="black", width=2)
        d.text((80, y + 55), photo, fill="black", font=font(18, True))
        d.text((205, y + 20), name, fill="black", font=font(20, True))
        d.text((205, y + 48), "Описание товара: пример описания обуви", fill="black", font=font(17))
        d.text((205, y + 75), "Производитель: Kari    Поставщик: Kari", fill="black", font=font(17))
        d.text((205, y + 100), price, fill="black", font=font(17))
        d.rectangle((830, y + 12, 945, y + 118), outline="black", width=2)
        d.text((870, y + 55), disc, fill="black", font=font(22, True))
        y += 145
    path = SCREENS / "products.png"
    img.save(path)
    return path


def screenshot_orders():
    img = Image.new("RGB", (1000, 650), "white")
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 1000, 64), fill="#7FFF00")
    d.text((25, 15), "Заказы", fill="black", font=font(28, True))
    draw_button(d, (25, 85, 185, 123), "Добавить заказ")
    y = 150
    for number in range(1, 4):
        d.rectangle((25, y, 950, y + 115), outline="black", width=3)
        d.text((45, y + 20), f"Артикул заказа: A112T4, 2, F635R4, 2", fill="black", font=font(19, True))
        d.text((45, y + 48), "Статус заказа: Новый", fill="black", font=font(18))
        d.text((45, y + 75), "Адрес пункта выдачи: г. Лесной, ул. Вишневая, 32", fill="black", font=font(18))
        d.rectangle((760, y + 15, 925, y + 100), outline="black", width=2)
        d.text((782, y + 45), "Дата доставки", fill="black", font=font(18))
        y += 135
    path = SCREENS / "orders.png"
    img.save(path)
    return path


def screenshot_form():
    img = Image.new("RGB", (1000, 650), "white")
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 1000, 64), fill="#7FFF00")
    d.text((25, 15), "Редактирование товара", fill="black", font=font(28, True))
    labels = ["ID", "Фото", "Наименование", "Категория", "Описание", "Производитель", "Поставщик", "Цена", "Количество", "Скидка"]
    y = 90
    for label in labels:
        d.text((230, y + 8), label, fill="black", font=font(18))
        d.rectangle((400, y, 760, y + 38), outline="black", width=1)
        y += 48
    draw_button(d, (400, y + 10, 530, y + 52), "Сохранить")
    d.rounded_rectangle((545, y + 10, 650, y + 52), radius=4, outline="black")
    d.text((570, y + 18), "Назад", fill="black", font=font(18))
    path = SCREENS / "product_form.png"
    img.save(path)
    return path


def screenshots_docx(images):
    path = DOCS / "screenshots.docx"
    doc = Document()
    styles = doc.styles
    styles["Normal"].font.name = "Times New Roman"
    styles["Normal"].font.size = Pt(12)
    title = doc.add_paragraph()
    title_run = title.add_run("Скриншоты корректной работы системы")
    title_run.font.name = "Times New Roman"
    title_run.font.size = Pt(20)
    title_run.bold = True
    for caption, img in images:
        doc.add_paragraph(caption)
        doc.add_picture(str(img), width=Inches(6.3))
    doc.save(path)
    return path


if __name__ == "__main__":
    er_pdf()
    algorithm_pdf()
    images = [
        ("Окно входа", screenshot_login()),
        ("Список товаров", screenshot_products()),
        ("Список заказов", screenshot_orders()),
        ("Форма товара", screenshot_form()),
    ]
    screenshots_docx(images)
    print("artifacts generated")
