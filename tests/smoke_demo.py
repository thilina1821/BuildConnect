import urllib.request, urllib.parse, urllib.error, http.cookiejar, re, time
BASE='http://127.0.0.1:8080'
def session(): return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()),urllib.request.ProxyHandler({}))
def get(op,path):
 with op.open(BASE+path,timeout=12) as res:return res.read().decode()
def post(op,path,data):
 try:
  with op.open(BASE+path,urllib.parse.urlencode(data).encode(),timeout=12) as res:return res.status,res.read().decode()
 except urllib.error.HTTPError as e: return e.code,e.read().decode()
def token(s):return re.search(r'name="csrf" value="([^"]+)"',s).group(1)
def reg(op,role,email,name):
 s=get(op,'/register'); p=dict(fullname=name,email=email,phone='0770000000',city='Gampaha',password='testPass123',confirmPassword='testPass123',role=role,csrf=token(s))
 status,body=post(op,'/register',p);assert status==200 and 'Registration successful!' in body,(status,body[:400])
 return body
def login(op,s,email):
 status,body=post(op,'/login',dict(csrf=token(s),email=email,password='testPass123'));assert status==200 and 'Welcome,' in body,(status,body[:400]);return body
for _ in range(30):
 try:
  assert 'Build your dream home' in get(session(),'/');break
 except Exception:time.sleep(1)
else:raise RuntimeError('Server not available')
a=session()
assert 'DEMO MODE' in get(a,'/')
assert 'No matching professionals' in get(a,'/contractors')
assert 'body{' in get(a,'/css/style.css')
s=reg(a,'contractor','contractor@example.test','Test Contractor')
bad,body=post(a,'/login',dict(csrf=token(s),email='contractor@example.test',password='incorrect'))
assert bad==400 and 'Incorrect email or password' in body
s=login(a,body,'contractor@example.test')
assert 'Your professional profile' in s
status,s=post(a,'/profile',dict(csrf=token(s),service='Mason',experience=7,description='Test masonry & plastering <sample>',availability='true'))
assert status==200 and 'Profile saved and published' in s
public=session()
s=get(public,'/contractors?city=Gampaha&service=Mason')
assert 'Test Contractor' in s and 'Log in to contact' in s and 'tel:' not in s and '&lt;sample&gt;' in s
assert 'Test Contractor' not in get(public,'/contractors?city=Kandy')
b=session()
s=reg(b,'owner','owner@example.test','Test Owner')
s=login(b,s,'owner@example.test')
assert 'HOUSE OWNER DASHBOARD' in s
status,_=post(b,'/profile',dict(csrf=token(s),service='Mason',experience=2,description='invalid owner attempt',availability='true'))
assert status==403
assert 'tel:0770000000' in get(b,'/contractors?city=Gampaha&service=Mason')
s=get(a,'/dashboard')
status,s=post(a,'/profile',dict(csrf=token(s),service='Mason',experience=7,description='Test description'))
assert status==200 and 'hidden from search' in s
assert 'No matching professionals' in get(public,'/contractors')
status,s=post(a,'/logout',dict(csrf=token(s)))
assert status==200 and 'Join now' in s
assert 'Log in to BuildConnect' in get(a,'/dashboard')
assert 'Firebase is not connected' in get(a,'/firebase-test')
print('PASS: demo home, CSS, directory, registrations, invalid password, login, role authorization, profile publication, search filters, contact privacy, HTML escaping, unpublish, logout and health.')
