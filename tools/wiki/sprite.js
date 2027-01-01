const cache=new Map(), imgs={};
function sprite(key){
 if(cache.has(key))return cache.get(key);
 const c=document.createElement('canvas');c.width=c.height=48;
 const ctx=c.getContext('2d');ctx.imageSmoothingEnabled=false;ctx.scale(3,3);
 for(const [id,u,v,w,h,x,y,a,b,tint,trans,shade] of icons[key]){
  const im=imgs[id],size=id.startsWith('minecraft:')?Math.min(im.height,im.width):im.height;
  ctx.save();if(trans)ctx.transform(...trans);
  ctx.translate(x+(w<0?a:0),y+(h<0?b:0));ctx.scale(Math.sign(w),Math.sign(h));
  if(shade&&shade<1)ctx.filter='brightness('+shade+')';
  ctx.drawImage(im,Math.min(u,u+w)*im.width,Math.min(v,v+h)*size,Math.abs(w)*im.width,Math.abs(h)*size,0,0,a,b);
  ctx.restore();
  if(tint){
   const pix=ctx.getImageData(0,0,48,48),d=pix.data;
   for(let i=0;i<d.length;i+=4)for(let j=0;j<3;j++)d[i+j]*=(tint>>(16-j*8)&255)/255;
   ctx.putImageData(pix,0,0);
  }
 }
 cache.set(key,c);return c;
}
