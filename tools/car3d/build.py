import bpy, bmesh, sys, math, mathutils
from mathutils import Vector, Matrix
glb, outdir = sys.argv[-2], sys.argv[-1]
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=glb)
body=[o for o in bpy.context.scene.objects if o.type=='MESH'][0]
# bake transform, scale to real length, sit on the ground, centre
bpy.context.view_layer.objects.active=body; body.select_set(True)
if body.parent:
    mw=body.matrix_world.copy(); body.parent=None; body.matrix_world=mw
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
# some generators lay the car along the other axis with its nose backwards: turn it nose to +X
ext=[max(v.co[i] for v in body.data.vertices)-min(v.co[i] for v in body.data.vertices) for i in range(3)]
if ext[1]>ext[0]:
    for v in body.data.vertices: v.co=Vector((-v.co.y, v.co.x, v.co.z))
vs=[v.co for v in body.data.vertices]
mn=Vector((min(v.x for v in vs),min(v.y for v in vs),min(v.z for v in vs)))
mx=Vector((max(v.x for v in vs),max(v.y for v in vs),max(v.z for v in vs)))
# real length, and the width the wheels and inner parts were built for
s=4.35/(mx.x-mn.x); sy=2.17/(mx.y-mn.y); sz=(s+sy)/2
for v in body.data.vertices:
    v.co=Vector(((v.co.x-(mn.x+mx.x)/2)*s,(v.co.y-(mn.y+mx.y)/2)*sy,(v.co.z-mn.z)*sz))
if len(body.data.polygons)>80000:
    bpy.context.view_layer.objects.active=body
    mod=body.modifiers.new("d","DECIMATE"); mod.ratio=72000/len(body.data.polygons); bpy.ops.object.modifier_apply(modifier="d")
body.name="body"; body.data.name="body"
print("SIZE", [round(max(v.co[i] for v in body.data.vertices)-min(v.co[i] for v in body.data.vertices),3) for i in range(3)])
# save the paint texture on its own, then drop materials from the body
img=None
for m in body.data.materials:
    for n in m.node_tree.nodes:
        if n.type=='TEX_IMAGE' and n.image and img is None and n.outputs[0].links and any(l.to_socket.name=='Base Color' for l in n.outputs[0].links): img=n.image
if img is None:
    img=[i for i in bpy.data.images if i.size[0]>0][0]
img.scale(2048,2048); img.filepath_raw=outdir+"/body.jpg"; img.file_format='JPEG'
bpy.context.scene.render.image_settings.quality=88; img.save()
body.data.materials.clear()
mat=bpy.data.materials.new("body"); body.data.materials.append(mat)
for p in body.data.polygons: p.use_smooth=True
# the wheels are fused into the body: find each one, cut it out, and build clean ones that can turn
import collections
def find_wheel(ax, sy):
    pts=[v.co for v in body.data.vertices if abs(v.co.x-ax)<0.75 and v.co.y*sy>0.68 and v.co.z<1.0]
    best=None
    for ix in range(-12,13):
        for iz in range(-8,9):
            for r in (0.36,0.38,0.40,0.42,0.44):
                cx=ax+ix*0.01; cz=r+iz*0.01
                inside=0; gap=0
                for q in pts:
                    d=math.hypot(q.x-cx,q.z-cz)
                    if d<r: inside+=1
                    elif d<r+0.035: gap+=1
                score=inside-12*gap
                if best is None or score>best[0]: best=(score,cx,cz,r)
    return best[1:]
CUT_Z,CUT_R=0.34,0.42
WHEELS={}
for name,(ax,sy) in {"wheel_fl":(1.30,1),"wheel_fr":(1.30,-1),"wheel_rl":(-1.23,1),"wheel_rr":(-1.23,-1)}.items():
    cx,cz,r=find_wheel(ax,sy)
    # the search also takes in part of the arch, by a different amount at each corner; cutting by what it
    # found leaves three arches ragged. Only where the wheel sits along the car is kept. Every wheel is
    # then cut out with the same circle, so all four arches come out alike.
    cz,r=CUT_Z,CUT_R
    WHEELS[name]=(cx,sy,cz,r); print("WHEEL",name,round(cx,3),round(cz,3),round(r,3))
bm=bmesh.new(); bm.from_mesh(body.data)
kill=[]
for f in bm.faces:
    for (cx,sy,cz,r) in WHEELS.values():
        # the whole fused wheel goes, its inner half too: left in, it shows as a ghost ring beside the real wheel
        if all(v.co.y*sy>0.45 and math.hypot(v.co.x-cx,v.co.z-cz)<r+0.012 for v in f.verts): kill.append(f); break
print("REMOVED", len(kill))
bmesh.ops.delete(bm, geom=kill, context='FACES')
# The arches the body came with are lumpy and none is centred on its wheel. Round each wheel, everything
# but the outer skin is taken away (the housing behind the lip), and the skin's edge is then drawn in to
# one clean circle about the hub, so all four arches are the same shape.
LIP=0.60
SILL=0.26      # below this is the floor and the sills, which are left alone
def near_wheel(co):
    for (cx,sy,cz,r) in WHEELS.values():
        if co.y*sy>0.45:
            d=math.hypot(co.x-cx,co.z-cz)
            if d<LIP: return (cx,sy,cz,r,d)
    return None
housing=[]
for f in bm.faces:
    c=f.calc_center_median(); w=near_wheel(c)
    if not w or c.z<SILL: continue
    cx,sy,cz,r,d=w
    # the housing is whatever sits inside the skin, or faces back in towards the hub
    inward=(f.normal.x*(c.x-cx)+f.normal.z*(c.z-cz))/max(d,1e-4)
    if c.y*sy<0.72 or inward<-0.25 or f.normal.y*sy<-0.3: housing.append(f)
bmesh.ops.delete(bm, geom=housing, context='FACES')
print("HOUSING", len(housing))
# the body is split along its texture seams, so a true open edge is found on a welded copy
welded=bm.copy(); bmesh.ops.remove_doubles(welded, verts=welded.verts, dist=1e-5)
key=lambda co:(round(co.x,4),round(co.y,4),round(co.z,4))
edge=set()
for e in welded.edges:
    if len(e.link_faces)==1:
        for v in e.verts: edge.add(key(v.co))
welded.free()
# how far out the lip sits now, round each wheel, in steps of a few degrees
BINS=60
lips={name:[9.0]*BINS for name in WHEELS}
def which(co):
    for name,(cx,sy,cz,r) in WHEELS.items():
        if co.y*sy>0.72 and co.z>SILL-0.04:
            d=math.hypot(co.x-cx,co.z-cz)
            if 1e-4<d<LIP: return name,d,int((math.atan2(co.z-cz,co.x-cx)+math.pi)/(2*math.pi)*BINS)%BINS
    return None
for v in bm.verts:
    if key(v.co) in edge:
        w=which(v.co)
        if w: lips[w[0]][w[2]]=min(lips[w[0]][w[2]],w[1])
for name,l in lips.items():
    # a step with no edge in it borrows its neighbours'; then each takes the middle of three, so one stray point cannot dent the arch
    for i in range(BINS):
        if l[i]>8: l[i]=min(l[(i-1)%BINS],l[(i+1)%BINS],l[(i-2)%BINS],l[(i+2)%BINS])
    lips[name]=[sorted((l[(i-1)%BINS],l[i],l[(i+1)%BINS]))[1] for i in range(BINS)]
# the skin is drawn in evenly, lip to the circle and less and less further out, so nothing folds over
moved=0
for v in bm.verts:
    w=which(v.co)
    if not w: continue
    name,d,i=w; cx,sy,cz,r=WHEELS[name]; L=lips[name][i]; R=r+0.012
    if L>8 or L>=LIP-0.02: continue
    to=R if d<=L else R+(d-L)*(LIP-R)/(LIP-L)
    if key(v.co) in edge and to<R+0.03: to=R
    blend=min(1.0,max(0.0,(v.co.z-(SILL-0.04))/0.10))
    k=1.0+(to/d-1.0)*blend
    v.co.x=cx+(v.co.x-cx)*k; v.co.z=cz+(v.co.z-cz)*k
    moved+=1
print("LIP", moved)
bm.normal_update(); bm.to_mesh(body.data); bm.free()
# thin the body only a little and leave its surface alone: it is split along seams that open up if moved
print("TRIS", len(body.data.polygons))
# clean shading: each point takes the average surface direction of everything within a few
# centimetres, so lumps, wiper and mirror creases stop catching the light. No point is moved.
from mathutils import kdtree
me=body.data
vn=[v.normal.copy() for v in me.vertices]
kd=kdtree.KDTree(len(me.vertices))
for i,v in enumerate(me.vertices): kd.insert(v.co,i)
kd.balance()
R=0.016
out=[]
for v in me.vertices:
    acc=Vector((0,0,0)); base=vn[v.index]
    for (co,i,d) in kd.find_range(v.co,R):
        if vn[i].dot(base)>0.2: acc+=vn[i]*(1.0-d/R)      # ignore the other side of thin panels
    out.append(acc.normalized() if acc.length>1e-6 else base)
me.normals_split_custom_set_from_vertices(out)

def obj(name, bm):
    me=bpy.data.meshes.new(name); bm.to_mesh(me); bm.free()
    o=bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(o)
    m=bpy.data.materials.new(name); me.materials.append(m)
    for p in me.polygons: p.use_smooth=True
    return o

def smooth(points, per=10):
    pts=[Vector(p) for p in points]; out=[]
    for i in range(len(pts)-1):
        p0=pts[max(i-1,0)]; p1=pts[i]; p2=pts[i+1]; p3=pts[min(i+2,len(pts)-1)]
        for k in range(per):
            t=k/per
            out.append(0.5*((2*p1)+(-p0+p2)*t+(2*p0-5*p1+4*p2-p3)*t*t+(-p0+3*p1-3*p2+p3)*t*t*t))
    out.append(pts[-1]); return out

def tube(bm, path, radius, seg=14, u0=0.0, u1=1.0):
    path=[Vector(p) for p in path]
    uv=bm.loops.layers.uv.verify()
    lens=[0.0]
    for a,b in zip(path,path[1:]): lens.append(lens[-1]+(b-a).length)
    total=lens[-1]; rings=[]; side=None
    for i,p in enumerate(path):
        t=(path[min(i+1,len(path)-1)]-path[max(i-1,0)]).normalized()
        # carry the ring's orientation along the path, so it never flips or pinches in a tight bend
        if side is None:
            side=t.cross(Vector((0,0,1)))
            if side.length<1e-3: side=t.cross(Vector((0,1,0)))
        else:
            side=side-t*side.dot(t)
        side.normalize(); nrm=side.cross(t).normalized()
        rings.append([bm.verts.new(p+radius*(math.cos(2*math.pi*j/seg)*side+math.sin(2*math.pi*j/seg)*nrm)) for j in range(seg)])
    for i in range(len(rings)-1):
        for j in range(seg):
            f=bm.faces.new([rings[i][j],rings[i][(j+1)%seg],rings[i+1][(j+1)%seg],rings[i+1][j]])
            us=[lens[i],lens[i],lens[i+1],lens[i+1]]
            for l,uu in zip(f.loops,us): l[uv].uv=(u0+(u1-u0)*uu/total, 0.0)

def tag(bm, before, v):
    """Gives every face made since [before] the same charge slot, read by the shader."""
    uv=bm.loops.layers.uv.verify()
    for f in bm.faces:
        if f not in before:
            for l in f.loops: l[uv].uv=(0.5, v)

def box(bm, c, size, bevel=0.02, v=0.0):
    before=set(bm.faces)
    r=bmesh.ops.create_cube(bm, size=1.0)
    vs=r['verts']
    for q in vs: q.co=Vector((q.co.x*size[0]+c[0], q.co.y*size[1]+c[1], q.co.z*size[2]+c[2]))
    es=list({e for q in vs for e in q.link_edges})
    if bevel>0: bmesh.ops.bevel(bm, geom=es, offset=bevel, segments=3, affect='EDGES')
    tag(bm, before, v)

def cyl(bm, c, radius, length, axis='Y', seg=40, radius2=None, v=0.0):
    before=set(bm.faces)
    r=bmesh.ops.create_cone(bm, cap_ends=True, segments=seg, radius1=radius, radius2=radius if radius2 is None else radius2, depth=length)
    rot=Matrix.Rotation(math.pi/2,4,'X') if axis=='Y' else (Matrix.Rotation(math.pi/2,4,'Y') if axis=='X' else Matrix.Identity(4))
    for q in r['verts']: q.co=rot@q.co+Vector(c)
    tag(bm, before, v)

def ring(bm, c, radius, thick, axis='Y', seg=40):
    """A thin raised band round a casing."""
    cyl(bm, c, radius, thick, axis, seg)

PARTS = outdir.rsplit('/',1)[0] + "/parts/"

def real(name, width, centre, bottom, turn=0.0, keep=0.5):
    """Brings in a model of the real component, sized by its width across the car and set in place."""
    before=set(bpy.context.scene.objects)
    bpy.ops.import_scene.gltf(filepath=PARTS+name+".glb")
    made=[o for o in bpy.context.scene.objects if o not in before]
    meshes=[o for o in made if o.type=='MESH']
    bpy.ops.object.select_all(action='DESELECT')
    for o in meshes:
        mw=o.matrix_world.copy(); o.parent=None; o.matrix_world=mw; o.select_set(True)
    bpy.context.view_layer.objects.active=meshes[0]
    if len(meshes)>1: bpy.ops.object.join()
    o=meshes[0]
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    for e in made:
        if e.type!='MESH': bpy.data.objects.remove(e)
    rot=Matrix.Rotation(turn,4,'Z')
    for v in o.data.vertices: v.co=rot@v.co
    xs=[v.co.x for v in o.data.vertices]; ys=[v.co.y for v in o.data.vertices]; zs=[v.co.z for v in o.data.vertices]
    k=width/(max(ys)-min(ys)); cx=(max(xs)+min(xs))/2; cy=(max(ys)+min(ys))/2; z0=min(zs)
    for v in o.data.vertices:
        v.co=Vector(((v.co.x-cx)*k+centre[0], (v.co.y-cy)*k+centre[1], (v.co.z-z0)*k+bottom))
    # keep the model exactly as made, with its own surface shading: thinning or relaxing it makes it lumpy
    if keep < 1.0:
        bpy.context.view_layer.objects.active=o
        mod=o.modifiers.new("d","DECIMATE"); mod.ratio=keep; bpy.ops.object.modifier_apply(modifier="d")
    bm=bmesh.new(); bm.from_mesh(o.data); bm.loops.layers.uv.verify(); bm.to_mesh(o.data); bm.free()
    o.name=name; o.data.name=name; o.data.materials.clear(); o.data.materials.append(bpy.data.materials.new(name))
    print("REAL", name, "size", [round((max(a)-min(a))*k,3) for a in (xs,ys,zs)], "faces", len(o.data.polygons))
    return o

FA=(WHEELS['wheel_fl'][0]+WHEELS['wheel_fr'][0])/2; RA=(WHEELS['wheel_rl'][0]+WHEELS['wheel_rr'][0])/2   # front and rear axle along the car
HUB=0.335
CELLS = 14

# ---- front and rear detail, laid onto the body's own surface ----
from mathutils.bvhtree import BVHTree
_bm=bmesh.new(); _bm.from_mesh(body.data); bvh=BVHTree.FromBMesh(_bm)
# a ray that slips through a gap in the body lands deep inside the car; a line drawn to that point
# would run straight through the cabin, so anything far behind the outer skin counts as a miss
XMAX=max(v.co.x for v in body.data.vertices); XMIN=min(v.co.x for v in body.data.vertices)
def nose(y,z,lift=0.012):
    hit=bvh.ray_cast(Vector((4.0,y,z)), Vector((-1,0,0)))
    if hit[0] is None or hit[0].x < XMAX-0.20-0.45*abs(y): return None
    return Vector((hit[0].x+lift,y,z))
def tail(y,z,lift=0.012):
    hit=bvh.ray_cast(Vector((-4.0,y,z)), Vector((1,0,0)))
    if hit[0] is None or hit[0].x > XMIN+0.20+0.45*abs(y): return None
    return Vector((hit[0].x-lift,y,z))
def runs(points):
    """Splits a list that may contain gaps (None) into the unbroken stretches."""
    out=[]; cur=[]
    for q in points:
        if q is None:
            if len(cur)>1: out.append(cur)
            cur=[]
        else: cur.append(q)
    if len(cur)>1: out.append(cur)
    even=[]
    for r in out:
        xs=[q.x for q in r]; n=len(xs)
        even.append([Vector((sum(xs[max(0,i-3):min(n,i+4)])/len(xs[max(0,i-3):min(n,i+4)]), q.y, q.z)) for i,q in enumerate(r)])
    return even
GZ0,GZP,GZ1=0.33,0.59,0.75          # bottom, pinch and top of the spindle grille
def gw(z):                           # its half width at a height
    return 0.37+(0.17-0.37)*(z-GZ0)/(GZP-GZ0) if z<GZP else 0.17+(0.29-0.17)*(z-GZP)/(GZ1-GZP)
bm=bmesh.new()
N=34
def side_line(off, rad):
    for side in (-1,1):
        for r in runs([nose(side*(gw(GZ0+(GZ1-GZ0)*i/N)+off), GZ0+(GZ1-GZ0)*i/N) for i in range(N+1)]): tube(bm,r,rad,10)
    for z,sgn in ((GZ0,-1),(GZ1,1)):
        w=gw(z)+off
        for r in runs([nose(-w+2*w*i/N, z+sgn*off) for i in range(N+1)]): tube(bm,r,rad,10)
side_line(0.0,0.012)                 # the chrome surround: a bold inner edge
side_line(0.026,0.006)               # and a finer outer one
# the mesh: rows of small diamonds that grow towards the bottom, as on the car
z=GZ0+0.02; row=0
while z<GZ1-0.015:
    h=0.030+0.020*(GZ1-z)/(GZ1-GZ0)            # diamond height at this row
    wdt=h*1.9; half=gw(z+h/2)-0.02
    y=-half+(wdt/2 if row%2 else 0.0)
    while y<half:
        if abs(y)+wdt/2<half+0.01:
            pts=[nose(y,z,0.006),nose(y+wdt/2,z+h/2,0.006),nose(y,z+h,0.006),nose(y-wdt/2,z+h/2,0.006),nose(y,z,0.006)]
            for r in runs(pts): tube(bm,r,0.0030,5)
        y+=wdt
    z+=h/2; row+=1
def emblem(at, place, k=1.0):
    """The marque's badge: a raised oval with a bold ring, and the L inside it."""
    cy,cz=at
    uvl=bm.loops.layers.uv.verify()
    A,B=0.092*k,0.060*k
    rim=[place(cy+A*math.cos(a), cz+B*math.sin(a), 0.014) for a in [2*math.pi*i/48 for i in range(48)]]
    if all(q is not None for q in rim):                      # a backing plate so the badge reads solid
        c=place(cy,cz,0.014); cv=bm.verts.new(c); vs=[bm.verts.new(q) for q in rim]
        for i in range(48): bm.faces.new([cv,vs[i],vs[(i+1)%48]])
    for (aa,bb,rad) in ((A,B,0.0085*k),(A*0.86,B*0.80,0.0035*k)):       # bold outer ring and a fine inner one
        for r in runs([place(cy+aa*math.cos(a), cz+bb*math.sin(a), 0.020) for a in [2*math.pi*i/48 for i in range(49)]]): tube(bm,r,rad,8)
    # the L: a leaning upright that sweeps into a long foot, drawn as two bold strokes
    up=[(0.030,0.040),(0.012,0.022),(-0.012,-0.004),(-0.034,-0.030)]
    foot=[(-0.034,-0.030),(0.000,-0.031),(0.040,-0.029),(0.064,-0.022)]
    for stroke in (up,foot):
        pts=smooth([(a*k,b*k,0) for a,b in stroke],6)
        for r in runs([place(cy+q.x, cz+q.y, 0.022) for q in pts]): tube(bm,r,0.0080*k,8)
emblem((0.0,0.690), nose)
emblem((0.0,0.93), tail, 0.9)
for sy in (-1,1):                    # fog lamps: a ring, a lens ring inside it, and the trim blade beside
    for rr,rad in ((0.055,0.007),(0.034,0.004)):
        for r in runs([nose(sy*0.70+rr*math.cos(a), 0.385+rr*math.sin(a)) for a in [2*math.pi*i/28 for i in range(29)]]): tube(bm,r,rad,8)
    for r in runs([nose(sy*(0.60+0.24*i/10), 0.455+0.03*i/10) for i in range(11)]): tube(bm,r,0.005,6)
obj("trim",bm)

def collar(bm, at, towards, radius, length=0.05):
    """A short sleeve where a pipe or cable meets a part."""
    a=Vector(at); d=(Vector(towards)-a).normalized()
    tube(bm,[a-d*0.004, a+d*length], radius, 16)

# hybrid battery: tray, 28 slim modules clamped between end plates, bus bar covers, junction block, air duct
def rbox(bm, c, size, turn, bevel=0.004):
    """A box turned about the car's side-to-side axis, for ribs set round a casing."""
    before=set(bm.faces)
    r=bmesh.ops.create_cube(bm, size=1.0); vs=r['verts']
    rot=Matrix.Rotation(turn,4,'Y')
    for q in vs: q.co=rot@Vector((q.co.x*size[0], q.co.y*size[1], q.co.z*size[2]))+Vector(c)
    if bevel>0: bmesh.ops.bevel(bm, geom=list({e for q in vs for e in q.link_edges}), offset=bevel, segments=2, affect='EDGES')
    tag(bm, before, 0.0)

bx=RA+0.22
bm=bmesh.new()
box(bm,(bx,0.0,0.412),(0.46,1.00,0.024),0.008)                       # tray
box(bm,(bx,0.0,0.432),(0.50,1.04,0.012),0.005)                       # tray lip
N=28; y0=-0.355; pitch=0.0300
for i in range(N):
    box(bm,(bx-0.01,y0+i*pitch,0.535),(0.30,0.0255,0.20),0.004)      # module
    box(bm,(bx-0.01,y0+i*pitch,0.641),(0.10,0.014,0.012),0.003)      # its vent
for y in (y0-0.027, y0+N*pitch-0.003): box(bm,(bx-0.01,y,0.535),(0.33,0.022,0.215),0.006)   # end plates
for x in (bx-0.13,bx+0.11): box(bm,(x,y0+(N-1)*pitch/2,0.648),(0.045,N*pitch+0.01,0.020),0.007)   # bus bar covers
for z in (0.47,0.60): tube(bm,[(bx-0.17,y0-0.03,z),(bx-0.17,y0+N*pitch,z)],0.008,10)                 # clamp rods
box(bm,(bx-0.205,0.06,0.50),(0.07,0.86,0.13),0.022)                  # cooling air duct
box(bm,(bx-0.01,-0.445,0.50),(0.34,0.10,0.15),0.012)                 # junction block
for x in (bx-0.10,bx-0.01,bx+0.08): box(bm,(x,-0.445,0.595),(0.065,0.07,0.05),0.008)    # relays
box(bm,(bx+0.175,-0.445,0.52),(0.05,0.07,0.09),0.012)                # service plug
obj("battery",bm)

# high voltage cable: battery, down to the floor, forward along the near sill, up to the inverter
bm=bmesh.new()
tube(bm, smooth([(bx+0.16,-0.47,0.50),(bx+0.34,-0.50,0.46),(bx+0.52,-0.50,0.31),(bx+0.90,-0.48,0.27),(0.2,-0.46,0.27),(FA-0.66,-0.42,0.27),(FA-0.46,-0.24,0.31),(FA-0.34,0.02,0.50),(FA-0.26,0.20,0.72),(FA-0.16,0.27,0.76)],14), 0.030, 16)
collar(bm,(bx+0.16,-0.47,0.50),(bx+0.34,-0.50,0.46),0.046); collar(bm,(FA-0.16,0.27,0.76),(FA-0.26,0.20,0.72),0.046)
obj("cable",bm)

# inverter: cast box with a bolted lid, cooling fins down one side, coolant ports and cable connectors
bm=bmesh.new()
ix,iy=FA+0.02,0.27
box(bm,(ix,iy,0.760),(0.320,0.380,0.120),0.014)
box(bm,(ix,iy,0.826),(0.300,0.360,0.016),0.008)                      # lid
box(bm,(ix-0.03,iy+0.02,0.840),(0.170,0.230,0.014),0.007)            # raised panel on the lid
for (dx,dy) in [(sx*0.138,sy*0.166) for sx in (-1,1) for sy in (-1,-0.34,0.34,1)]+[(0.0,-0.166),(0.0,0.166)]:
    cyl(bm,(ix+dx,iy+dy,0.838),0.008,0.010,axis='Z',seg=12)          # lid bolts
for i in range(11): box(bm,(ix+0.172,iy-0.150+i*0.030,0.752),(0.030,0.010,0.092),0.003)    # fins
for dy in (-0.07,0.03): tube(bm,[(ix-0.16,iy+dy,0.735),(ix-0.215,iy+dy,0.735)],0.016,16)    # coolant ports
for dx in (-0.07,0.05): box(bm,(ix+dx,iy+0.205,0.765),(0.085,0.045,0.060),0.010)            # cable connectors
for (sx,sy) in ((-1,-1),(-1,1),(1,-1),(1,1)): box(bm,(ix+sx*0.150,iy+sy*0.200,0.706),(0.045,0.030,0.014),0.005)   # feet
for dx in (-0.07,0.0,0.07):
    tube(bm, smooth([(ix+dx,iy+0.06,0.705),(ix+dx,iy+0.07,0.685),(ix+dx*0.7,iy+0.06,0.662)],5), 0.013, 10)
obj("inverter",bm)

# transaxle: two motor-generators side by side with ribbed casings, flange to the engine, differential behind
bm=bmesh.new()
mx,mz=FA+0.05,0.47
cyl(bm,(mx,0.055,mz),0.200,0.030,seg=64)                             # flange that bolts to the engine
for k in range(12):
    a=2*math.pi*k/12; cyl(bm,(mx+0.186*math.cos(a),0.073,mz+0.186*math.sin(a)),0.011,0.012,seg=10)
cyl(bm,(mx,0.160,mz),0.152,0.180,seg=64)                             # generator
cyl(bm,(mx,0.350,mz),0.174,0.200,seg=64)                             # drive motor
cyl(bm,(mx,0.462,mz),0.174,0.026,seg=64,radius2=0.120)               # end cover
cyl(bm,(mx,0.480,mz),0.060,0.020,seg=32)
for k in range(18):                                                   # cooling ribs along each casing
    a=2*math.pi*k/18
    rbox(bm,(mx+0.157*math.cos(a),0.160,mz+0.157*math.sin(a)),(0.016,0.150,0.009),-a,0.002)
    rbox(bm,(mx+0.179*math.cos(a),0.350,mz+0.179*math.sin(a)),(0.016,0.170,0.009),-a,0.002)
for y in (0.252,): cyl(bm,(mx,y,mz),0.182,0.012,seg=64)              # joint between the two
dx_,dz_=FA-0.20,0.335
cyl(bm,(dx_,0.230,dz_),0.105,0.200,seg=48)                           # differential
cyl(bm,(dx_,0.230,dz_),0.118,0.030,seg=48)
box(bm,((mx+dx_)/2,0.230,(mz+dz_)/2-0.02),(abs(mx-dx_),0.180,0.150),0.030)   # casing joining it to the motors
for y in (0.115,0.345): cyl(bm,(dx_,y,dz_),0.052,0.040,seg=28)       # shaft outputs
box(bm,(mx,0.300,mz+0.190),(0.150,0.150,0.040),0.012)                # cable terminal block
obj("motor",bm)

# petrol engine: sump, block, head, cover with four coils, intake manifold in front, shielded exhaust behind
bm=bmesh.new()
ex,ey=FA+0.03,-0.25
box(bm,(ex,ey,0.250),(0.300,0.440,0.085),0.030)                      # sump
box(bm,(ex,ey,0.430),(0.360,0.500,0.280),0.016)                      # block
for i in range(4): box(bm,(ex-0.184,ey-0.165+i*0.11,0.430),(0.012,0.060,0.200),0.004)      # block ribs, rear face
box(bm,(ex,ey,0.630),(0.340,0.490,0.120),0.014)                      # head
box(bm,(ex-0.01,ey,0.722),(0.230,0.460,0.070),0.026)                 # cover
cyl(bm,(ex+0.06,ey+0.17,0.765),0.024,0.016,axis='Z',seg=24)          # oil filler cap
for i in range(4):
    y=ey-0.165+i*0.11
    box(bm,(ex-0.03,y,0.770),(0.085,0.050,0.034),0.008)              # coil
    cyl(bm,(ex-0.03,y,0.745),0.020,0.050,axis='Z',seg=20)
    tube(bm, smooth([(ex+0.165,y,0.650),(ex+0.235,y,0.690),(ex+0.300,y,0.640),(ex+0.305,y,0.540),(ex+0.265,y,0.470)],8), 0.034, 18)   # intake runner
    tube(bm, smooth([(ex-0.165,y,0.640),(ex-0.215,y,0.630),(ex-0.245,y*0.6+ey*0.4,0.560)],6), 0.026, 14)                             # exhaust header
cyl(bm,(ex+0.255,ey,0.450),0.058,0.470,seg=40)                       # intake plenum
cyl(bm,(ex+0.255,ey+0.262,0.450),0.045,0.060,seg=32)                 # throttle body
box(bm,(ex-0.225,ey,0.585),(0.050,0.420,0.150),0.022)                # exhaust heat shield
box(bm,(ex,ey-0.258,0.470),(0.330,0.018,0.370),0.010)                # timing cover
cyl(bm,(ex,ey-0.276,0.345),0.082,0.022,seg=48); cyl(bm,(ex,ey-0.290,0.345),0.040,0.016,seg=32)        # crank pulley
cyl(bm,(ex+0.12,ey-0.276,0.560),0.050,0.022,seg=36)                  # water pump
obj("engine",bm)
ey=-0.26

# exhaust: from the headers back under the floor to a silencer at the rear
bm=bmesh.new()
tube(bm, smooth([(FA-0.27,ey,0.56),(FA-0.42,-0.12,0.34),(FA-0.75,-0.06,0.20),(0.0,-0.04,0.17),(RA+1.12,-0.04,0.17),(RA+0.45,0.16,0.27),(RA-0.10,0.22,0.30),(RA-0.42,0.24,0.31)],12), 0.032, 14)
cyl(bm,(FA-0.95,-0.06,0.19),0.06,0.30,axis='X',seg=24)
cyl(bm,(RA-0.50,0.24,0.31),0.085,0.42,axis='Y',seg=28)
collar(bm,(FA-0.27,ey,0.56),(FA-0.42,-0.12,0.34),0.046,0.05)
obj("exhaust",bm)

# fuel tank: low moulded tank with ribs, pump module and lock ring on top, two straps, filler neck
bm=bmesh.new()
tx,ty=RA+0.88,0.05
box(bm,(tx,ty,0.305),(0.460,0.780,0.190),0.060)
for dy in (-0.26,0.0,0.26): box(bm,(tx,ty+dy,0.402),(0.300,0.050,0.012),0.005)             # ribs
cyl(bm,(tx-0.02,ty+0.11,0.410),0.082,0.022,axis='Z',seg=48)          # pump module
cyl(bm,(tx-0.02,ty+0.11,0.418),0.096,0.010,axis='Z',seg=48)          # lock ring
cyl(bm,(tx-0.02,ty+0.11,0.432),0.030,0.020,axis='Z',seg=24)
for dy in (-0.19,0.30):                                               # straps
    box(bm,(tx,ty+dy,0.404),(0.470,0.040,0.006),0.002)
    for sx in (-1,1): box(bm,(tx+sx*0.233,ty+dy,0.310),(0.006,0.040,0.190),0.002)
tube(bm, smooth([(tx+0.02,ty+0.36,0.360),(tx-0.06,ty+0.50,0.430),(tx-0.20,ty+0.66,0.620),(tx-0.26,ty+0.74,0.720)],8), 0.030, 18)   # filler neck
obj("tank",bm)

# fuel line: from the tank forward along the far sill and up to the engine
bm=bmesh.new()
tube(bm, smooth([(RA+0.86,0.16,0.445),(RA+1.02,0.27,0.41),(RA+1.3,0.38,0.27),(0.2,0.38,0.27),(FA-0.66,0.38,0.27),(FA-0.48,0.20,0.30),(FA-0.36,-0.10,0.44),(FA-0.20,-0.22,0.62),(FA-0.02,-0.26,0.70)],14), 0.016, 12)
collar(bm,(RA+0.86,0.16,0.445),(RA+1.02,0.27,0.41),0.026,0.04); collar(bm,(FA-0.02,-0.26,0.70),(FA-0.20,-0.22,0.62),0.026,0.04)
obj("fuel",bm)

# radiator at the nose, with the two coolant hoses to the engine and the loop that cools the inverter
bm=bmesh.new()
rx=FA+0.60
box(bm,(rx,0.0,0.52),(0.035,0.74,0.36),0.008)
for i in range(19): box(bm,(rx+0.022,-0.342+i*0.038,0.52),(0.012,0.006,0.33),0.0)
for z in (0.712,0.328): box(bm,(rx,0.0,z),(0.05,0.78,0.03),0.008)
obj("radiator",bm)
bm=bmesh.new()
hose=[(rx-0.02,-0.30,0.69),(rx-0.14,-0.34,0.72),(FA+0.20,-0.36,0.70),(FA+0.10,-0.30,0.66)]
tube(bm, smooth(hose,8),0.022,14); collar(bm,hose[0],hose[1],0.030,0.04); collar(bm,hose[-1],hose[-2],0.030,0.04)
back=[(FA+0.14,-0.42,0.36),(FA+0.36,-0.40,0.34),(rx-0.10,-0.34,0.34),(rx-0.02,-0.30,0.36)]
tube(bm, smooth(back,8),0.022,14); collar(bm,back[0],back[1],0.030,0.04); collar(bm,back[-1],back[-2],0.030,0.04)
loop=[(rx-0.02,0.30,0.69),(rx-0.16,0.33,0.74),(FA+0.24,0.30,0.76),(FA-0.135,0.30,0.735)]
tube(bm, smooth(loop,8),0.016,12); collar(bm,loop[0],loop[1],0.023,0.035)
obj("coolant",bm)

# air intake: the airbox ahead of the motors and its duct to the throttle
bm=bmesh.new()
box(bm,(FA+0.40,0.32,0.56),(0.20,0.26,0.16),0.03)
for i in range(4): box(bm,(FA+0.40,0.23+i*0.06,0.645),(0.17,0.012,0.012),0.004)
duct=[(FA+0.40,0.19,0.56),(FA+0.38,0.10,0.52),(FA+0.30,0.05,0.47),(FA+0.285,0.02,0.45)]
tube(bm, smooth(duct,8),0.038,16); collar(bm,duct[0],duct[1],0.048,0.04)
snout=[(FA+0.50,0.32,0.58),(FA+0.58,0.34,0.62),(rx-0.03,0.34,0.66)]
tube(bm, smooth(snout,6),0.032,14)
obj("intake",bm)

# drive shafts: from the differential out to each front wheel, light runs outward
bm=bmesh.new()
tube(bm, smooth([(FA-0.20,0.365,0.335),(FA-0.10,0.56,0.335),(FA,0.74,HUB)],8),0.024,16)
tube(bm, smooth([(FA-0.20,0.095,0.335),(FA-0.20,-0.30,0.335),(FA-0.10,-0.56,0.335),(FA,-0.74,HUB)],8),0.024,16)
for (x,y) in ((FA-0.165,0.44),(FA-0.03,0.69),(FA-0.165,-0.44),(FA-0.03,-0.69)): cyl(bm,(x,y,0.335),0.046,0.070,seg=24)   # joints
obj("shaft",bm)

# front brake discs with their calipers
bm=bmesh.new()
for y in (0.78,-0.78):
    cyl(bm,(FA,y,HUB),0.150,0.022,seg=48); cyl(bm,(FA,y,HUB),0.080,0.05,seg=32)
    box(bm,(FA+0.105,y,HUB+0.07),(0.07,0.07,0.11),0.012)
obj("brakes",bm)

# floor: one flat sheet under the car; its light and road marks are drawn by the app
bm=bmesh.new(); uvl=bm.loops.layers.uv.verify()
fv=[bm.verts.new(Vector(q)) for q in ((-7,-4.5,0.004),(7,-4.5,0.004),(7,4.5,0.004),(-7,4.5,0.004))]
bm.faces.new(fv)
obj("floor",bm)

# wheels: tyre, rim and ten spokes, each its own object centred on its hub so it can spin
def wheel(name, cx, sy, cz, r):
    bm=bmesh.new(); uv=bm.loops.layers.uv.verify()
    w=0.215; yc=0.0
    prof=[(r-0.10,-w/2),(r-0.035,-w/2),(r,-w/2+0.035),(r,w/2-0.035),(r-0.035,w/2),(r-0.10,w/2)]   # tyre section
    seg=56
    def lathe(profile, close=False):
        rings=[[bm.verts.new(Vector((pr*math.cos(2*math.pi*j/seg), py, pr*math.sin(2*math.pi*j/seg)))) for j in range(seg)] for pr,py in profile]
        n=len(rings)
        for i in range(n-1 if not close else n):
            for j in range(seg):
                bm.faces.new([rings[i][j],rings[i][(j+1)%seg],rings[(i+1)%n][(j+1)%seg],rings[(i+1)%n][j]])
    lathe(prof, close=True)
    rr=r-0.10
    lathe([(rr,-w/2+0.01),(rr,w/2-0.01)])                       # rim barrel
    lathe([(rr,sy*(w/2-0.02)),(rr-0.02,sy*(w/2-0.035))])        # rim lip on the outside
    for k in range(10):
        a=2*math.pi*k/10
        ca,sa=math.cos(a),math.sin(a); half=0.016
        y0=sy*(w/2-0.035); y1=sy*(w/2-0.065)
        q=[]
        for (rad,dy) in ((0.055,y0+sy*0.02),(rr-0.01,y0)):
            for side in (-1,1):
                for yy in (dy,dy-(y0-y1)):
                    q.append(bm.verts.new(Vector((rad*ca-side*half*sa, yy, rad*sa+side*half*ca))))
        i0,i1,i2,i3,o0,o1,o2,o3=q
        for fv in ((i0,i2,o2,o0),(i1,o1,o3,i3),(i0,o0,o1,i1),(i2,i3,o3,o2)): bm.faces.new(fv)
    lathe([(0.0,sy*(w/2-0.01)),(0.06,sy*(w/2-0.015)),(0.065,sy*(w/2-0.07))])   # hub cap
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    for f in bm.faces:
        for l in f.loops: l[uv].uv=(0.5,0.5)
    o=obj(name,bm); o.location=Vector((cx, sy*0.845, cz)); return o
TYRE=0.335   # real tyre size; the found circles also take in the arch
for name,(cx,sy,cz,r) in WHEELS.items(): wheel(name,cx,sy,TYRE,TYRE)

for o in list(bpy.context.scene.objects):
    if o.type=='MESH' and o.name not in ('body','floor'):
        bm=bmesh.new(); bm.from_mesh(o.data); bm.loops.layers.uv.verify(); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); bm.to_mesh(o.data); bm.free()
        for q in o.data.polygons: q.use_smooth=True
        bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active=o
        mod=o.modifiers.new('n','WEIGHTED_NORMAL'); mod.keep_sharp=False; mod.mode='FACE_AREA_WITH_ANGLE'; mod.weight=60
        bpy.ops.object.modifier_apply(modifier='n')
        print('PART', o.name, len(o.data.polygons))
bpy.ops.object.select_all(action='SELECT')
bpy.ops.export_scene.gltf(filepath=outdir+"/car.glb", export_format='GLB', export_apply=True, export_yup=True, export_tangents=False, export_materials='EXPORT', export_image_format='NONE')
# check picture: side and top, body as wireframe so the parts show
sc=bpy.context.scene; sc.render.engine='BLENDER_WORKBENCH'; sc.display.shading.show_xray=True; sc.display.shading.xray_alpha=0.25
sc.display.shading.color_type='OBJECT'
for o in sc.objects:
    if o.type=='MESH': o.color=(0.2,0.5,1,1) if o.name!='body' else (0.7,0.7,0.7,1)
sc.render.resolution_x=1200; sc.render.resolution_y=600
cam=bpy.data.objects.new("cam", bpy.data.cameras.new("cam")); sc.collection.objects.link(cam); sc.camera=cam
cam.data.type='ORTHO'; cam.data.ortho_scale=5.0
for name,loc in [("side",(0,10,0.7)),("top",(0,0,10)),("q",(6,7,4)),("front",(10,0.001,0.7)),("fq",(8,5,2.2))]:
    cam.location=Vector(loc); cam.rotation_euler=(Vector((0,0,0.7))-cam.location).to_track_quat('-Z','Y').to_euler()
    sc.render.filepath=f"{outdir}/chk_{name}.png"; bpy.ops.render.render(write_still=True)
