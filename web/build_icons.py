from PIL import Image,ImageDraw
for n in (192,512):
    im=Image.new('RGB',(n,n),'#0B6B4F')
    d=ImageDraw.Draw(im)
    def box(a):return tuple(int(x*n/192) for x in a)
    d.rounded_rectangle(box((49,38,116,151)),radius=int(n*12/192),fill='#e2f5e8')
    d.rounded_rectangle(box((60,50,105,89)),radius=int(n*5/192),fill='#0B6B4F')
    d.line([box((115,75,0,0))[:2],box((138,75,0,0))[:2],box((146,90,0,0))[:2],box((146,132,0,0))[:2]],fill='#e2f5e8',width=int(n*8/192),joint='curve')
    d.rounded_rectangle(box((42,142,124,153)),radius=int(n*4/192),fill='#e2f5e8')
    im.save('web/icon-'+str(n)+'.png')
