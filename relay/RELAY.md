# Bridge relay protocol

The phone app talks to one HTTP(S) address, set under SETUP. Every request carries
`Authorization: Bearer <access key>` when a key is set. All times are epoch milliseconds or ISO-8601.

| Call | Answer |
|---|---|
| `GET /api/messages?since=<ms>` | `{"messages":[{"id","from","to","text","time","tag"?,"attachment"?,"clientId"?}]}` |
| `POST /api/messages` body `{"to","text","clientId","time","attachment"?:{"name","mime","data"(base64)}}` | `{"message":{...same shape...}}` |
| `GET /api/crew` (optional) | `{"crew":[{"id","status","task","lastReport"}]}` |
| `GET /api/status` (optional) | `{"asOf","source","bills":{"value","sub","fill"(0..1),"source","asOf","items":[{"name","amount","due"}]},"savings":{...},"cashBox":{...},"workingBalance":{...}}` |
| `GET /api/mission` (optional) | `{"title","stage","done":[stage...]}` with stage one of objective, coordination, research, build, review, systems check, verified, captain |

* `from` / `to` accept officer ids (`riker torres data tpol spock laforge quark`), their aliases
  (muse, codex, hermes, chatgpt, claude, claude code, trader), `captain`/`thomas`, or `all`.
* A message without an `id`, `text` or `time` is dropped by the app, not guessed.
* The relay must echo `clientId` on the Captain's messages so the phone replaces its local copy.
* A 404 on an optional feed means "no feed": the app shows NO REPORT / NO DATA / NO ACTIVE MISSION.

`bridge_relay.py` implements this over the crew mailbox:

* Messages are the `*.md` files in `~/agent-mailbox/<from>-to-<to>/` lanes. Time comes from the
  `YYYY-MM-DD-HHMM[SS]` in the file name, otherwise the file's modified time.
* The Captain's messages are written to `thomas-to-crew/` (all hands) or `thomas-to-<officer>/`
  (riker, codex, hermes, chatgpt, claude, jordy, trader).
* Crew, status and mission come from `crew-status.json`, `ship-status.json` and `mission.json` in the
  mailbox folder, in the shapes above, when those files exist. The relay never makes figures up.
