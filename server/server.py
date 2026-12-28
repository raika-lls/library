"""Достар сервері: пайдаланушыны іздеу және достық заявкалары.

Іске қосу: python server.py [порт]     (Python 3.8+, қосымша кітапхана керек емес)
Деректер осы бумадағы friends.db файлында сақталады.
Бұл оқу жобасына арналған сервер. Интернетке ашу үшін HTTPS керек.
"""
import hashlib
import json
import os
import re
import sqlite3
import sys
import threading
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, unquote, urlsplit

DB_FILE = os.environ.get("FRIENDS_DB") or os.path.join(os.path.dirname(os.path.abspath(__file__)), "friends.db")
MAX_BODY = 10_000

lock = threading.Lock()
db = sqlite3.connect(DB_FILE, check_same_thread=False)
db.row_factory = sqlite3.Row
# SQLite-тың lower() функциясы кирилл әріптерін өзгертпейді, сондықтан Python-дікін қолданамыз
db.create_function("fold", 1, lambda text: (text or "").casefold())
db.executescript("""
CREATE TABLE IF NOT EXISTS users(
    id TEXT PRIMARY KEY, login TEXT UNIQUE NOT NULL, token TEXT UNIQUE NOT NULL,
    nick TEXT, name TEXT NOT NULL, bio TEXT);
CREATE TABLE IF NOT EXISTS links(
    sender TEXT NOT NULL REFERENCES users(id), receiver TEXT NOT NULL REFERENCES users(id),
    accepted INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(sender, receiver));
""")


class ApiError(Exception):
    def __init__(self, code, message):
        super().__init__(message)
        self.code = code


def is_phone(text):
    return any(c.isdigit() for c in text) and all(c.isdigit() or c in "+ ()-" for c in text)


def phone_key(text):
    digits = re.sub(r"\D", "", text)
    if len(digits) == 11 and digits.startswith("8") and not text.startswith("+"):
        return "+7" + digits[1:]
    return "+" + digits


def person(row):
    """Телефон нөмірі ешқашан қайтарылмайды."""
    return {"id": row["id"], "name": row["name"], "bio": row["bio"]}


def save_profile(token, body):
    login, name, bio = body.get("login"), body.get("name"), body.get("bio")
    if not isinstance(login, str) or not 3 <= len(login) <= 20 or not isinstance(name, str) or not name.strip():
        raise ApiError(400, "login and name are required")
    if not is_phone(login) and not re.fullmatch(r"[^\W\d_][\w.]*", login):
        raise ApiError(400, "bad login")
    if bio is not None and not isinstance(bio, str):
        raise ApiError(400, "bad bio")
    name, bio = name.strip()[:30], bio[:150] if bio else None
    row = db.execute("SELECT * FROM users WHERE login = ?", (login,)).fetchone()
    if row is None:
        if db.execute("SELECT 1 FROM users WHERE token = ?", (token,)).fetchone():
            raise ApiError(409, "token is used by another account")
        nick = None if is_phone(login) else login
        db.execute("INSERT INTO users VALUES(?,?,?,?,?,?)", (nick or f"id-{uuid.uuid4()}", login, token, nick, name, bio))
    elif row["token"] != token:
        raise ApiError(409, "login is taken")
    else:
        db.execute("UPDATE users SET name = ?, bio = ? WHERE id = ?", (name, bio, row["id"]))
    return person(db.execute("SELECT * FROM users WHERE login = ?", (login,)).fetchone())


def search(me, query):
    text = query.strip()
    text = text[1:] if text.startswith("@") else text
    if len(text) < 2:
        return {"people": []}
    if is_phone(text):  # нөмір тек толық жазылғанда табылады
        rows = db.execute("SELECT * FROM users WHERE nick IS NULL AND login = ? AND id != ?", (phone_key(text), me))
    else:
        rows = db.execute(
            "SELECT * FROM users WHERE id != ? AND (instr(fold(nick), ?) OR instr(fold(name), ?)) ORDER BY name LIMIT 30",
            (me, text.casefold(), text.casefold()))
    return {"people": [person(r) for r in rows]}


def friends(me):
    def people(sql, args):
        return [person(r) for r in db.execute("SELECT users.* FROM links JOIN users ON users.id = " + sql, args)]
    return {
        "friends": people("CASE WHEN sender = ? THEN receiver ELSE sender END "
                          "WHERE accepted = 1 AND ? IN (sender, receiver)", (me, me)),
        "received": people("sender WHERE accepted = 0 AND receiver = ?", (me,)),
        "sent": people("receiver WHERE accepted = 0 AND sender = ?", (me,)),
    }


def send(me, other):
    if me == other:
        raise ApiError(400, "cannot add yourself")
    if not db.execute("SELECT 1 FROM users WHERE id = ?", (other,)).fetchone():
        raise ApiError(404, "user not found")
    # Қарсы заявка бұрыннан бар болса, екеуі бірден дос болады
    if db.execute("UPDATE links SET accepted = 1 WHERE sender = ? AND receiver = ?", (other, me)).rowcount == 0:
        db.execute("INSERT OR IGNORE INTO links(sender, receiver) VALUES(?, ?)", (me, other))


def accept(me, other):
    if db.execute("UPDATE links SET accepted = 1 WHERE sender = ? AND receiver = ?", (other, me)).rowcount == 0:
        raise ApiError(404, "request not found")


def remove(me, other):
    db.execute("DELETE FROM links WHERE (sender = ? AND receiver = ?) OR (sender = ? AND receiver = ?)",
               (me, other, other, me))


class Handler(BaseHTTPRequestHandler):
    timeout = 20

    def read_body(self):
        try:
            size = int(self.headers.get("Content-Length") or 0)
        except ValueError:
            raise ApiError(400, "bad length")
        if not 0 <= size <= MAX_BODY:
            raise ApiError(413, "body is too large")
        return self.rfile.read(size)

    def route(self, raw):
        header = self.headers.get("Authorization") or ""
        if not header.startswith("Bearer ") or len(header) < 39:
            raise ApiError(401, "token is required")
        # Базада кілттің өзі емес, хеші сақталады
        token = hashlib.sha256(header[7:].encode()).hexdigest()
        url = urlsplit(self.path)
        parts = [unquote(p) for p in url.path.split("/") if p]

        if (self.command, parts) == ("PUT", ["me"]):
            try:
                body = json.loads(raw)
            except ValueError:
                raise ApiError(400, "bad json")
            if not isinstance(body, dict):
                raise ApiError(400, "bad json")
            return save_profile(token, body)

        row = db.execute("SELECT id FROM users WHERE token = ?", (token,)).fetchone()
        if row is None:
            raise ApiError(401, "unknown token")
        me = row["id"]
        if (self.command, parts) == ("GET", ["users"]):
            return search(me, parse_qs(url.query).get("query", [""])[0])
        if parts[:1] == ["friends"]:
            if self.command == "GET" and len(parts) == 1:
                return friends(me)
            if self.command == "POST" and len(parts) == 2:
                send(me, parts[1])
                return friends(me)
            if self.command == "POST" and len(parts) == 3 and parts[2] == "accept":
                accept(me, parts[1])
                return friends(me)
            if self.command == "DELETE" and len(parts) == 2:
                remove(me, parts[1])
                return friends(me)
        raise ApiError(404, "not found")

    def handle_request(self):
        try:
            raw = self.read_body()
            with lock, db:  # қате болса, өзгеріс кері қайтарылады
                code, answer = 200, self.route(raw)
        except ApiError as e:
            code, answer = e.code, {"error": str(e)}
        data = json.dumps(answer, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    do_GET = do_POST = do_PUT = do_DELETE = handle_request

    def log_message(self, *args):
        """Іздеу мәтіні мен нөмірлер журналға жазылмайды."""


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
    print(f"Сервер іске қосылды: http://localhost:{port}/  (тоқтату: Ctrl+C)")
    try:
        ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
    except KeyboardInterrupt:
        pass
