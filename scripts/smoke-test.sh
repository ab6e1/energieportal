#!/usr/bin/env bash
# Durchstich über die REST-API: Tarifsuche → Auftrag → Einreichen → Übergabe → Annahme → Audit-Prüfung.
set -euo pipefail
B=${API:-http://localhost:8080/api}
PW=${DEMO_PW:-Demo-Passwort-2026!}
CJ=$(mktemp)
c(){ curl -s -b "$CJ" -c "$CJ" -H "X-XSRF-TOKEN: $(grep XSRF "$CJ" 2>/dev/null | awk '{print $7}')" -H 'Content-Type: application/json' "$@"; }
login(){ : > "$CJ"; c "$B/auth/csrf" >/dev/null; c -X POST "$B/auth/login" -d "{\"email\":\"$1\",\"password\":\"$PW\"}" >/dev/null; }
j(){ python3 -c "import json,sys; d=json.load(sys.stdin); print(eval(sys.argv[1]))" "$1"; }

login kunde@demo.local
TID=$(c "$B/tariffs?plz=47623&sparte=STROM&verbrauchKwh=2500" | j "d[0]['id']")
OID=$(c -X POST "$B/orders" -d "{\"tariffId\":\"$TID\",\"jahresverbrauchKwh\":2500,\"anrede\":\"Herr\",\"vorname\":\"Max\",\"nachname\":\"Mustermann\",\"geburtsdatum\":\"1980-01-01\",\"plz\":\"47623\",\"ort\":\"Kevelaer\",\"strasse\":\"Hauptstr.\",\"hausnummer\":\"1\",\"email\":\"max@example.org\",\"zahlungsart\":\"LASTSCHRIFT\",\"kontoinhaber\":\"Max Mustermann\",\"iban\":\"DE89 3704 0044 0532 0130 00\",\"wechselart\":\"LIEFERANTENWECHSEL\",\"wunschtermin\":\"2027-03-01\",\"maloId\":\"41373559241\",\"vorversorger\":\"Stadtwerke X\"}" | j "d['id']")
echo "Auftrag $OID angelegt"
echo -n "Ohne Pflicht-Einwilligungen: "; c -X POST "$B/orders/$OID/submit" -H "Idempotency-Key: $OID" -d '{"einwilligungen":{"AGB":true},"unterschriftName":"Max Mustermann"}' -o /dev/null -w "%{http_code}\n"
echo -n "Mit Einwilligungen: "; c -X POST "$B/orders/$OID/submit" -H "Idempotency-Key: $OID" -d '{"einwilligungen":{"AGB":true,"DATENSCHUTZ":true,"WIDERRUFSBELEHRUNG":true,"KUENDIGUNGSVOLLMACHT":true,"SEPA_MANDAT":true},"unterschriftName":"Max Mustermann"}' | j "d['status'] + ' IBAN ' + d['ibanMaskiert']"
sleep 2
login backoffice@demo.local
HID=$(c "$B/backoffice/handovers" | j "[r for r in d if r['auftrag']['id']=='$OID'][0]['uebergabe']['id']")
c "$B/backoffice/handovers/$HID/copy-help" | j "' | '.join(s['titel'] for s in d['abschnitte'])"
c -X POST "$B/backoffice/handovers/$HID/complete" -d '{"portalAuftragsnummer":"PC-12345"}' | j "'Übergabe ' + d['status']"
c -X POST "$B/backoffice/orders/$OID/decision" -d '{"status":"ANGENOMMEN"}' | j "'Auftrag ' + d['status']"
login admin@demo.local
c "$B/admin/audit/verify"; echo
c "$B/admin/audit?objektId=$OID" | j "', '.join(e['aktion'] for e in d)"
rm -f "$CJ"
