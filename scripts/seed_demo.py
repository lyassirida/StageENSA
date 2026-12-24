#!/usr/bin/env python3
"""Fill a LOCAL StageENSA instance with sample accounts and activity.

Everything goes through the normal REST API, so all business rules apply.
Reports and defenses are not created: the business rules (RG34, RG38) only
allow them once an internship has started.

The app must be running. Usage:  python3 scripts/seed_demo.py

Optional environment variables: BASE_URL, COORD_PASSWORD.
"""
import datetime as dt
import http.cookiejar
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

BASE = os.environ.get("BASE_URL", "http://localhost:5173").rstrip("/") + "/api"
COORD_EMAIL = "coord.iid@ensa.ma"
COORD_PASSWORD = os.environ.get("COORD_PASSWORD", "StageENSA-local-coord-2026!")
PASSWORD = "StageDemo2026!"

if urllib.parse.urlparse(BASE).hostname not in ("localhost", "127.0.0.1"):
    sys.exit("Refusing to run: sample data is only meant for a local instance.")

TODAY = dt.date.today()
PDF = (b"%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
       b"2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
       b"3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]>>endobj\n"
       b"trailer<</Root 1 0 R>>\n%%EOF\n")


def day(n):
    return (TODAY + dt.timedelta(days=n)).isoformat()


class Client:
    def __init__(self):
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def call(self, method, path, body=None, form=None, files=None):
        headers, data = {}, None
        if body is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(body).encode()
        elif form is not None or files is not None:
            boundary = uuid.uuid4().hex
            parts = []
            for key, value in (form or {}).items():
                parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"\r\n\r\n{value}\r\n'.encode())
            for key, filename in (files or {}).items():
                parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"; filename="{filename}"\r\n'
                             f'Content-Type: application/pdf\r\n\r\n'.encode() + PDF + b"\r\n")
            data = b"".join(parts) + f"--{boundary}--\r\n".encode()
            headers["Content-Type"] = f"multipart/form-data; boundary={boundary}"
        request = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=60) as response:
                raw = response.read()
        except urllib.error.HTTPError as error:
            raise RuntimeError(f"{method} {path} -> {error.code}: {error.read().decode(errors='replace')[:300]}")
        except urllib.error.URLError as error:
            sys.exit(f"Cannot reach {BASE}. Is the app running? ({error.reason})")
        return json.loads(raw) if raw else None


def login(email, password=PASSWORD):
    client = Client()
    client.call("POST", "/auth/login", {"email": email, "password": password})
    return client


def step(label, action):
    """Run an optional action: report a failure and carry on."""
    try:
        result = action()
        print("  ok  ", label)
        return result
    except RuntimeError as error:
        print("  SKIP", label, "-", error)
        return None


# (first name, last name, email name, year)
STUDENTS = [
    ("Salma", "Bennani", "salma", 5), ("Youssef", "El Amrani", "youssef", 5),
    ("Imane", "Tazi", "imane", 4), ("Mehdi", "Ouazzani", "mehdi", 4),
    ("Khadija", "Alaoui", "khadija", 4), ("Anas", "Berrada", "anas", 5),
    ("Hajar", "Chraibi", "hajar", 4),  # stays pending
]
# (name, slug, sector, city, contact)
COMPANIES = [
    ("Atlas Numérique", "atlas", "Cloud et DevOps", "Casablanca", "Nadia Fassi"),
    ("Rif Data", "rifdata", "Data et IA", "Rabat", "Karim Idrissi"),
    ("Oasis Logiciels", "oasis", "Génie logiciel", "Marrakech", "Sara Kettani"),
    ("Zenith Réseaux", "zenith", "Réseaux et cybersécurité", "Tanger", "Omar Sefrioui"),  # stays pending
]
TEACHERS = [
    ("Ahmed", "Naciri", "naciri", "Ingénierie des données"),
    ("Fatima", "Zahraoui", "zahraoui", "Génie logiciel"),
    ("Hicham", "Lahlou", "lahlou", "Intelligence artificielle"),
]
# (company, title, type, months, places, skills)
OFFERS = [
    ("atlas", "Plateforme de déploiement continu", "PFE", 5, 2, "Docker, Kubernetes, CI/CD"),
    ("rifdata", "Prévision de la demande par apprentissage", "PFE", 6, 1, "Python, Machine Learning"),
    ("oasis", "Application mobile de gestion des visites", "STAGE_ETE", 2, 3, "React, Spring Boot"),
    ("atlas", "Tableau de bord de supervision", "STAGE_ETE", 2, 2, "Grafana, SQL"),
    ("rifdata", "Nettoyage et qualité des données", "STAGE_ETE", 3, 1, "SQL, ETL"),
]


def student_mail(slug):
    return f"{slug}@etu.stagedemo.ma"


def company_mail(slug):
    return f"rh@{slug}.stagedemo.ma"


def teacher_mail(slug):
    return f"{slug}@prof.stagedemo.ma"


def main():
    try:
        coord = login(COORD_EMAIL, COORD_PASSWORD)
    except RuntimeError as error:
        sys.exit(f"Coordinator login failed. Set COORD_PASSWORD to its password.\n{error}")

    if any(s["email"] == student_mail("salma") for s in coord.call("GET", "/coordinateur/etudiants")):
        sys.exit("Sample data is already there (salma@etu.stagedemo.ma exists). Nothing to do.")

    refs = coord.call("GET", "/public/referentiels")
    iid = next(f["id"] for f in refs["filieres"] if f["code"] == "IID")

    print("Accounts")
    for i, (first, last, slug, year) in enumerate(STUDENTS, 1):
        step(f"student {first} {last}", lambda: Client().call("POST", "/auth/register/etudiant", {
            "email": student_mail(slug), "password": PASSWORD, "nom": last, "prenom": first,
            "telephone": f"06110000{i:02d}", "numeroEtudiant": f"DEMO-{TODAY.year}-{i:03d}",
            "filiereId": iid, "anneeEtude": year}))
    for name, slug, sector, city, contact in COMPANIES:
        step(f"company {name}", lambda: Client().call("POST", "/auth/register/entreprise", {
            "email": company_mail(slug), "password": PASSWORD, "nom": name, "prenom": "",
            "telephone": "0522000000", "raisonSociale": name, "secteur": sector, "ville": city,
            "responsable": contact, "adresse": city, "siteWeb": f"https://{slug}.example"}))
    for first, last, slug, specialty in TEACHERS:
        step(f"teacher {first} {last}", lambda: coord.call("POST", "/coordinateur/enseignants", {
            "email": teacher_mail(slug), "password": PASSWORD, "nom": last, "prenom": first,
            "telephone": "0661000000", "departement": "Mathématiques et Informatique",
            "specialite": specialty}))

    print("Approvals (Hajar and Zenith Réseaux are left pending on purpose)")
    approve = {"approuver": True, "motif": None}
    for s in coord.call("GET", "/coordinateur/etudiants"):
        if s["email"].endswith("@etu.stagedemo.ma") and s["email"] != student_mail("hajar"):
            step(f"approve {s['email']}", lambda: coord.call("POST", f"/coordinateur/etudiants/{s['id']}/validation", approve))
    pending_names = {c[0] for c in COMPANIES[:3]}
    for c in coord.call("GET", "/coordinateur/entreprises"):
        if c["raisonSociale"] in pending_names:
            step(f"approve {c['raisonSociale']}", lambda: coord.call("POST", f"/coordinateur/entreprises/{c['id']}/validation", approve))

    companies = {slug: login(company_mail(slug)) for _, slug, *_ in COMPANIES[:3]}

    print("Offers")
    offers = {}
    for n, (slug, title, kind, months, places, skills) in enumerate(OFFERS):
        start = 30 + n
        offer = step(title, lambda: companies[slug].call("POST", "/offres", {
            "titre": title, "description": f"{title}. Vous rejoignez une équipe de cinq personnes, avec un tuteur dédié.",
            "type": kind, "dureeMois": months, "dateDebut": day(start), "dateFin": day(start + months * 30),
            "lieu": next(c[3] for c in COMPANIES if c[1] == slug), "competencesDemandees": skills,
            "nombrePlaces": places, "dateLimite": day(20), "filiereIds": [iid], "soumettre": True}))
        # The last offer stays pending so the coordinator has one to review.
        if offer and n < len(OFFERS) - 1:
            step(f"publish {title}", lambda: coord.call("POST", f"/offres/{offer['id']}/validation", approve))
            offers[n] = offer["id"]

    students = {}
    for first, _, slug, _ in STUDENTS[:6]:
        client = step(f"sign in {first}", lambda: login(student_mail(slug)))
        if client:
            students[slug] = client
            step(f"CV for {first}", lambda: client.call("POST", "/auth/profil/etudiant/cv", files={"file": "cv.pdf"}))

    print("Applications")

    def apply(slug, offer_index):
        students[slug].call("POST", "/candidatures/postuler", form={
            "offreId": offers[offer_index], "lettreMotivation": "Votre sujet correspond à mon projet professionnel."})
        company = companies[OFFERS[offer_index][0]]
        mine = [c for c in company.call("GET", "/candidatures/entreprise")
                if c["etudiant"]["email"] == student_mail(slug) and c["offre"]["id"] == offers[offer_index]]
        return company, mine[0]["id"]

    def interview(company, cid):
        company.call("POST", f"/candidatures/{cid}/examiner")
        company.call("POST", f"/candidatures/{cid}/entretien", {
            "dateHeure": f"{day(7)}T10:00:00", "lieuOuLien": "Visioconférence", "notes": "Entretien technique"})

    def convention_for(slug, offer_index):
        company, cid = apply(slug, offer_index)
        interview(company, cid)
        company.call("POST", f"/candidatures/{cid}/accepter")
        conv = students[slug].call("POST", f"/candidatures/{cid}/confirmer")
        company.call("PUT", f"/conventions/{conv['id']}/completer", {
            "tuteurEntreprise": "Rachid Amine", "tuteurEmail": "tuteur@example.ma", "tuteurTelephone": "0600000000",
            "sujet": OFFERS[offer_index][1], "missions": "Analyse, conception, développement et documentation.",
            "gratificationPrevue": True, "montantGratification": 2500})
        return company, conv["id"]

    teachers = {t["email"]: t["id"] for t in coord.call("GET", "/coordinateur/enseignants")}

    def signed(slug, offer_index, teacher):
        _, conv = convention_for(slug, offer_index)
        coord.call("POST", f"/conventions/{conv}/validation", approve)
        coord.call("POST", f"/conventions/{conv}/encadrant/{teachers[teacher_mail(teacher)]}")
        students[slug].call("POST", f"/conventions/{conv}/signer", files={"file": "convention.pdf"})
        return conv

    step("Salma: signed PFE convention with a supervisor", lambda: signed("salma", 0, "naciri"))
    step("Youssef: PFE convention waiting for validation", lambda: convention_for("youssef", 1))
    step("Imane: validated summer internship", lambda: signed("imane", 2, "zahraoui"))

    def accepted():
        company, cid = apply("mehdi", 3)
        interview(company, cid)
        company.call("POST", f"/candidatures/{cid}/accepter")

    step("Mehdi: accepted, waiting for his confirmation", accepted)
    step("Khadija: interview planned", lambda: interview(*apply("khadija", 2)))
    step("Khadija: second application", lambda: apply("khadija", 3))
    step("Anas: application just sent", lambda: apply("anas", 0))

    print(f"\nDone. Every sample account uses the password: {PASSWORD}")
    print("  Students :", ", ".join(student_mail(s[2]) for s in STUDENTS))
    print("  Companies:", ", ".join(company_mail(c[1]) for c in COMPANIES))
    print("  Teachers :", ", ".join(teacher_mail(t[2]) for t in TEACHERS))


if __name__ == "__main__":
    main()
