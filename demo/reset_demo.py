#!/usr/bin/env python3
"""
puts the firestore database back to the saved demo state in one step

    python3 demo/reset_demo.py           reset everything to demo_state.json
    python3 demo/reset_demo.py --check   only print what a reset would change, writes nothing
    python3 demo/reset_demo.py --save    save the database as it is right now as the new demo state

what a reset does
- campsites lotteries reservations notifications messages go back to exactly the snapshot,
  anything made since then gets deleted and anything changed gets rewritten
- ratings and availability inside each campsite go back too
- users in the snapshot get their name roles picture and notifications list back,
  emails and phone numbers are never saved or touched, users made later are left alone
- a campsite or profile picture that got deleted is uploaded again from demo/images

needs python 3 and internet, nothing to install, it uses the same open firestore rules as the app
"""
import json, os, sys, urllib.error, urllib.parse, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
STATE = os.path.join(HERE, 'demo_state.json')
IMAGES = os.path.join(HERE, 'images')
PROJECT = 'campsiteapp-660c1'
BUCKET = 'campsiteapp-660c1.firebasestorage.app'
DB = f'https://firestore.googleapis.com/v1/projects/{PROJECT}/databases/(default)/documents'
STORAGE = f'https://firebasestorage.googleapis.com/v0/b/{BUCKET}/o'

COLLECTIONS = ['campsites', 'lotteries', 'reservations', 'notifications', 'messages']
SUBCOLLECTIONS = ['ratings', 'availability']  # live under each campsite
PRIVATE_USER_FIELDS = {'email', 'phone'}       # never saved into the repo
SINGULAR = {'campsites': 'campsite', 'lotteries': 'lottery', 'reservations': 'reservation', 'notifications': 'notification',
            'messages': 'message', 'ratings': 'rating', 'availability': 'availability'}


# ---------- firestore and storage calls

def call(url, method='GET', body=None, headers=None, raw=False):
    req = urllib.request.Request(url, data=body, method=method, headers=headers or {})
    with urllib.request.urlopen(req) as r:
        data = r.read()
    return data if raw else (json.loads(data) if data else {})


def list_docs(path):
    """every document in a collection as {id: fields}, follows the pages"""
    out, token = {}, None
    while True:
        url = f'{DB}/{path}?pageSize=300' + (f'&pageToken={token}' if token else '')
        try:
            page = call(url)
        except urllib.error.HTTPError as e:
            if e.code == 404: return out
            raise
        for d in page.get('documents', []):
            out[d['name'].split('/')[-1]] = d.get('fields', {})
        token = page.get('nextPageToken')
        if not token: return out


def write_doc(path, fields, mask=None):
    url = f'{DB}/{path}'
    if mask: url += '?' + '&'.join('updateMask.fieldPaths=' + urllib.parse.quote(m) for m in mask)
    call(url, 'PATCH', json.dumps({'fields': fields}).encode(), {'Content-Type': 'application/json'})


def delete_doc(path):
    try: call(f'{DB}/{path}', 'DELETE')
    except urllib.error.HTTPError as e:
        if e.code != 404: raise


def storage_path_of(url):
    """campsiteImages/abc from a firebase download url, or None if its not one of ours"""
    if not url or not url.startswith(STORAGE + '/'): return None
    return urllib.parse.unquote(url[len(STORAGE) + 1:].split('?')[0])


def url_works(url):
    try:
        call(url, raw=True); return True
    except urllib.error.HTTPError:
        return False


def upload(storage_path, file):
    """uploads a picture and gives back its new download url"""
    q = urllib.parse.quote(storage_path, safe='')
    with open(file, 'rb') as f:
        r = call(f'{STORAGE}?uploadType=media&name={q}', 'POST', f.read(), {'Content-Type': 'image/jpeg'})
    return f"{STORAGE}/{q}?alt=media&token={r['downloadTokens']}"


def local_image(storage_path):
    return os.path.join(IMAGES, storage_path.replace('/', '__') + '.jpg')


def s(v):
    return v.get('stringValue') if isinstance(v, dict) else None


def shrink(file):
    """
    takes the camera info off a saved picture and makes it at most 1280px so the repo copy stays small
    and doesnt carry someones phone model or where and when it was taken, needs imagemagick
    """
    import shutil, subprocess
    tool = shutil.which('magick') or shutil.which('convert')
    if not tool:
        print('  imagemagick not found, kept', os.path.basename(file), 'as is, it may still have camera info in it')
        return
    subprocess.run([tool, file, '-auto-orient', '-strip', '-resize', '1280x1280>', '-quality', '85', file], check=True)


# ---------- save

def save():
    state = {'collections': {}, 'subcollections': {}, 'users': {}}
    for c in COLLECTIONS:
        state['collections'][c] = list_docs(c)
    for cid in state['collections']['campsites']:
        for sub in SUBCOLLECTIONS:
            docs = list_docs(f'campsites/{cid}/{sub}')
            if docs: state['subcollections'].setdefault(cid, {})[sub] = docs
    for uid, fields in list_docs('users').items():
        state['users'][uid] = {k: v for k, v in fields.items() if k not in PRIVATE_USER_FIELDS}

    # keep a copy of every picture the demo uses so a reset can put it back
    os.makedirs(IMAGES, exist_ok=True)
    urls = [s(f.get('imageUrl')) for f in state['collections']['campsites'].values()]
    urls += [s(f.get('profileImageUrl')) for f in state['users'].values()]
    kept = 0
    for url in urls:
        path = storage_path_of(url)
        if not path: continue
        try:
            data = call(url, raw=True)
        except urllib.error.HTTPError:
            print('  couldnt download picture', path, 'it wont be restorable'); continue
        with open(local_image(path), 'wb') as f: f.write(data)
        shrink(local_image(path))
        kept += 1

    with open(STATE, 'w') as f: json.dump(state, f, indent=1, sort_keys=True)
    counts = {c: len(v) for c, v in state['collections'].items()}
    print('saved demo state:', counts, '| users', len(state['users']), '| pictures', kept)


# ---------- reset

def reset(dry):
    if not os.path.exists(STATE): sys.exit('no demo_state.json yet, run with --save first')
    state = json.load(open(STATE))
    changes = 0

    def act(msg, fn, *a):
        nonlocal changes
        changes += 1
        print(('  would ' if dry else '  ') + msg)
        if not dry: fn(*a)

    def sync(path, want, label):
        live = list_docs(path)
        for i in live:
            if i not in want:
                if path == 'campsites':  # its ratings and picture go with it
                    for sub in SUBCOLLECTIONS:
                        for j in list_docs(f'campsites/{i}/{sub}'):
                            act(f'delete {sub} {j} of extra campsite', delete_doc, f'campsites/{i}/{sub}/{j}')
                    pic = storage_path_of(s(live[i].get('imageUrl')))
                    if pic: act(f'delete picture {pic}', lambda p: call(f"{STORAGE}/{urllib.parse.quote(p, safe='')}", 'DELETE'), pic)
                act(f'delete {label} {i} ({describe(live[i])})', delete_doc, f'{path}/{i}')
        for i, fields in want.items():
            if live.get(i) != fields:
                act(f"{'fix' if i in live else 'recreate'} {label} {i} ({describe(fields)})", write_doc, f'{path}/{i}', fields)

    print('== documents')
    for c in COLLECTIONS:
        sync(c, state['collections'][c], SINGULAR[c])
    for cid in state['collections']['campsites']:
        for sub in SUBCOLLECTIONS:
            sync(f'campsites/{cid}/{sub}', state['subcollections'].get(cid, {}).get(sub, {}), SINGULAR[sub])

    print('== users')
    live_users = list_docs('users')
    for uid, fields in state['users'].items():
        live = {k: v for k, v in live_users.get(uid, {}).items() if k not in PRIVATE_USER_FIELDS}
        if live != fields:
            act(f"{'fix' if uid in live_users else 'recreate'} user {describe(fields)}", write_doc, f'users/{uid}', fields, list(fields))

    print('== pictures')
    fixed_urls = {}
    for kind, coll, field in [('campsite', state['collections']['campsites'], 'imageUrl'), ('user', state['users'], 'profileImageUrl')]:
        for i, fields in coll.items():
            url = s(fields.get(field))
            path = storage_path_of(url)
            if not path or url_works(url): continue
            if not os.path.exists(local_image(path)):
                print(f'  missing picture {path} and no local copy, skipping'); continue
            changes += 1
            if dry:
                print(f'  would upload picture {path} again'); continue
            new = upload(path, local_image(path))
            fields[field] = {'stringValue': new}
            write_doc(f"{'campsites' if kind == 'campsite' else 'users'}/{i}", {field: fields[field]}, [field])
            fixed_urls[path] = new
            print(f'  uploaded picture {path} again')
    if fixed_urls:  # the new links become part of the demo state so the next reset doesnt upload them again
        with open(STATE, 'w') as f: json.dump(state, f, indent=1, sort_keys=True)

    print(('nothing to change, already in the demo state' if changes == 0 else
           f'{changes} change{"s" if changes != 1 else ""} ' + ('found, run without --check to apply' if dry else 'made, back to the demo state')))


def describe(fields):
    for k in ['name', 'content', 'contents', 'title', 'checkIn']:
        if s(fields.get(k)): return s(fields[k])[:50]
    return ''


if __name__ == '__main__':
    arg = sys.argv[1] if len(sys.argv) > 1 else ''
    if arg == '--save':
        if input('this replaces the saved demo state with the database as it is now, type yes: ').strip() != 'yes':
            sys.exit('not saved')
        save()
    elif arg in ('', '--check'):
        reset(dry=arg == '--check')
    else:
        sys.exit(__doc__)
