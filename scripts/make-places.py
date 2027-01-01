"""Rebuilds backend/src/main/resources/places.tsv.gz.
Usage: python make-places.py cities500.json places.tsv.gz   (cities500.json is in the geonamescache package)
"""
import json,sys,gzip
src,out=sys.argv[1],sys.argv[2]
d=json.load(open(src))
us=[];world={}
for c in d.values():
    n=c['name']
    if c['countrycode']=='US' and len(c['admin1code'])==2 and c['admin1code'].isalpha():
        us.append((n,c['admin1code'],round(c['latitude'],4),round(c['longitude'],4),c['population']))
    elif c['countrycode'] not in('US','PR') and c['population']>=300000:
        world[n]=max(world.get(n,0),c['population'])
us.sort(key=lambda r:(-r[4],r[0],r[1]))
L=['# US towns of 500 people or more, and large cities elsewhere (state "-"). Data: GeoNames (geonames.org), CC BY 4.0.']
L+=['\t'.join(map(str,r)) for r in us]+[f'{n}\t-\t0\t0\t{p}' for n,p in sorted(world.items())]
b=('\n'.join(L)+'\n').encode()
with open(out,'wb') as f:
    with gzip.GzipFile('', 'wb', 9, f, mtime=0) as z: z.write(b)
print(len(us),len(world),len(b))
