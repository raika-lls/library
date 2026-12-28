import json, html
ids='kara-soz sails waves underground-children blind-musician dog-heart notes uncle-dream chairs'.split()
data={'coins':100,'books':{f'std-{i}':{'id':f'std-{i}','title':i,'author':'-','year':1900,'pages':0} for i in ids},
      'shelves':{f'std-{i}':'DONE' for i in ids}}
open('/tmp/prefs.xml','w').write("<map><string name='user'>demo</string><string name='data:demo'>%s</string></map>"%html.escape(json.dumps(data),quote=False))
