// Draw the cover in lot coordinates. Heights project straight up.
{
  const point = (x,y,z=0) => [350+x-y, 125+(x+y)*.49-z]
  const path = (color,...points) => '<polygon fill="'+color+'" points="'+points.map(p=>point(...p)).join(' ')+'"/>'
  const rect = (x,y,w,h,c,z=0) => path(c,[x,y,z],[x+w,y,z],[x+w,y+h,z],[x,y+h,z])
  function box(x,y,w,h,z,d,top,right,left) {
    return path(right,[x+w,y,z],[x+w,y+h,z],[x+w,y+h,z+d],[x+w,y,z+d])+
      path(left,[x,y+h,z],[x+w,y+h,z],[x+w,y+h,z+d],[x,y+h,z+d])+
      rect(x,y,w,h,top,z+d)
  }
  const repeat = (n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join('')
  const white='#e9f6ff', post='#6586a9', dark='#112741', mint='#54f7ce'
  const pole=(x,y,h)=>box(x-4,y-4,9,9,0,6,post,dark,'#34557b')+box(x-1,y-1,3,3,6,h,white,post,'#9ec8ef')
  function tree(x,y,h){
    const [a,b]=point(x,y)
    return pole(x,y,25)+'<g transform="translate('+a+' '+b+') scale('+h/60+')"><ellipse cy="-44" rx="17" ry="30" fill="url(#leaf)"/><ellipse cx="-6" cy="-50" rx="8" ry="18" fill="#5ff7cb" opacity=".16"/></g>'
  }
  function car(x,y,palette,animated=false){
    const [top,side,front]=palette
    const glass='url(#glass)'
    const wheel=(a,b)=>'<g transform="translate('+point(a,b,10)+') skewY(-26)"><ellipse rx="8" ry="10" fill="#07172b"/><ellipse rx="5" ry="6" fill="#93aac4"/><ellipse rx="3" ry="4" fill="#284264"/></g>'
    return '<g class="'+(animated?'driver':'')+'">'+rect(x-2,y,48,90,'#06162988')+
      box(x,y,43,84,7,14,top,side,front)+wheel(x+43,y+15)+wheel(x+43,y+68)+
      box(x+2,y+84,10,1,15,4,white,white,'#fffce0')+box(x+31,y+84,10,1,15,4,white,white,'#fffce0')+
      box(x+14,y+84,15,1,10,6,dark,dark,dark)+
      path(side,[x+43,y+9,21],[x+39,y+21,35],[x+39,y+49,35],[x+43,y+66,21])+
      path(glass,[x+43,y+13,22],[x+40,y+22,33],[x+40,y+33,33],[x+43,y+33,22])+
      path(glass,[x+43,y+36,22],[x+40,y+36,33],[x+40,y+48,33],[x+43,y+62,22])+
      path(glass,[x+4,y+49,35],[x+39,y+49,35],[x+42,y+65,21],[x+1,y+65,21])+
      rect(x+4,y+21,35,28,top,35)+rect(x+7,y+21,29,2,'#ffffff55',35)+
      rect(x+5,y+68,34,1,'#ffffff66',21)+'</g>'
  }
  const blue=['#569dff','#174aae','#2566de'], silver=[white,'#8ea8c5','#bdcee0'], coral=['#ff8768','#bf393b','#ee5145']
  let scene = '<defs><linearGradient id="leaf" x2="1" y2=".5"><stop stop-color="#39e6ae"/><stop offset="1" stop-color="#047177"/></linearGradient><linearGradient id="glass" x2=".2" y2="1"><stop stop-color="#0b203b"/><stop offset="1" stop-color="#355e89"/></linearGradient><linearGradient id="asphalt" x2=".8" y2="1"><stop stop-color="#48668d"/><stop offset="1" stop-color="#253d61"/></linearGradient></defs>'
  scene+=box(0,0,320,320,-25,22,post,'#19365a','#234771')+box(0,0,320,320,-5,5,'url(#asphalt)','#668cb6','#91b2d6')
  for(const y of [25,200]){
    scene+=rect(19,y,282,95,'#a8c8ed')+rect(21,y+2,278,91,'#30496b')
    for(let i=0;i<5;i++) scene+=rect(74+i*56,y,2,95,'#b8d2f0')
  }
  for(const [x,y] of [[77,27],[245,27],[21,202],[189,202]]){
    scene+=rect(x,y,53,91,mint)+rect(x+2,y+2,49,87,'#217277')+
    '<g transform="translate('+point(x+26,y+45)+') matrix(1 .49 -1 .49 0 0)"><circle r="14" stroke="'+mint+'" fill="none" stroke-width="2"/><path d="M-7 0l5 5 10-11" stroke="'+mint+'" stroke-width="3" fill="none"/></g>'
  }
  scene+=repeat(11,i=>rect(i*30,159,15,2,'#93aecf'))+repeat(6,i=>rect(18,127+i*11,21,6,white))
  for(const x of [84,220]) scene+=path(white,[x,135],[x+22,135],[x+22,130],[x+35,138],[x+22,146],[x+22,141],[x,141])
  for(const y of [0,300]) scene+=box(0,y,320,20,0,5,'#57829a',post,'#34557b')+box(2,y+2,316,16,5,2,'#149184',post,dark)
  scene+=tree(22,10,56)+tree(51,10,77)+tree(276,10,70)+tree(301,10,52)
  scene+=pole(110,10,78)+'<g transform="translate('+point(110,10,87)+') skewY(26)"><rect x="-31" y="-43" width="64" height="68" rx="8" fill="#13438d"/><rect x="-36" y="-40" width="64" height="68" rx="8" stroke="white" stroke-width="3" fill="#2878f8"/><text y="15" x="-4" text-anchor="middle" fill="white" font-family="Arial" font-size="58" font-weight="bold">P</text></g>'
  for(const x of [216,15]) {
    const y=x===15?102:12
    scene+=pole(x,y,85)+box(x-2,y,4,27,89,4,white,post,white)+box(x-3,y+18,6,13,87,3,white,white,mint)
  }
  scene+=car(26,31,silver)+car(138,31,blue)+car(194,31,coral)+car(82,206,blue)+car(138,206,silver)+car(250,206,blue,true)
  scene+=tree(20,310,65)+tree(46,310,46)+tree(205,310,53)+tree(233,310,73)+tree(262,310,51)
  scene+=box(304,116,12,12,0,30,'#ffdb85','#f79341','#ffb450')+box(304,116,12,12,30,6,white,dark,dark)+
    '<g class="gate">'+box(310,124,3,68,26,5,white,white,post)+repeat(5,i=>box(310,130+i*13,3,6,26,5,'#ff8466','#f85252',post))+'</g>'
  document.getElementById('art').innerHTML='<svg viewBox="0 0 700 480">'+scene+'</svg>'
}
