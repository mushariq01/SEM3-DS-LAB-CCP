'use strict'
const $ = id => document.getElementById(id)
const view = $('view'), modal = $('modal')
const rates = { Bike:20, Car:50, Truck:80 }
const tabs = ['Parking lot','Waiting queue','History','Data structures']
const time = ms => new Date(ms).toLocaleString('en-GB')
const elapsed = v => Math.max(0, Math.floor((Date.now()-v.arrival)/60000))
const hours = min => Math.max(1,Math.ceil(min/60))
const fee = (v,min) => hours(min)*rates[v.type]
const number = i => String(i+1).padStart(2,'0')
const reduced = () => matchMedia('(prefers-reduced-motion: reduce)').matches
const button = (id,label,style='') => `<button id="${id}" class="${style}">${label}</button>`
const panel = (title,content) => `<section class="panel"><h2>${title}</h2>${content}</section>`

function emptyLot(){
  return {slots:Array(20).fill(null),buffer:Array(20).fill(null),head:0,count:0,
    undo:[],history:null,log:null,ins:0,outs:0,revenue:0,next:1}
}
let lot = emptyLot(), tab = 0, busy = false, noticeTimer
const position = offset => (lot.head+offset)%20
const queue = () => Array.from({length:lot.count},(_,i)=>lot.buffer[position(i)])
const find = plate => [...lot.slots,...queue()].find(v=>v?.plate===plate)
const locationOf = v => lot.slots.includes(v) ? 'Slot '+number(lot.slots.indexOf(v)) : 'Queue #'+(queue().indexOf(v)+1)
function log(message){
  lot.log = {message,at:Date.now(),next:lot.log}
}
function* nodes(head){
  for(let n=head;n;n=n.next) yield n
}
function register(plate,type){
  if(!/^[A-Z0-9-]{2,15}$/.test(plate) || !/[A-Z0-9]/.test(plate)) return 'Use 2–15 characters including a letter or digit. Only A–Z, 0–9 and hyphens are allowed.'
  if(find(plate)) return plate+' is already active in '+locationOf(find(plate))+'.'
  if(lot.count===20){
    log('Rejected '+plate+' because the lot and queue are full.')
    return 'Both the parking lot and queue are full.'
  }
  const index = lot.slots.indexOf(null)
  const v = {id:lot.next++,plate,type,arrival:Date.now()}
  if(index<0){
    lot.buffer[position(lot.count++)]=v
  }else lot.slots[index]=v
  lot.ins++
  lot.undo.push(v)
  if(lot.undo.length>50) lot.undo.shift()
  log(plate+' · '+type+' registered · '+locationOf(v))
}
function release(index){
  lot.slots[index]=null
  if(!lot.count) return ''
  const v=lot.buffer[lot.head]
  lot.slots[index]=v
  lot.buffer[lot.head]=null
  lot.head=position(1)
  lot.count--
  const message=v.plate+' moved to '+locationOf(v)+'.'
  log(message)
  return ' '+message
}
function checkout(v,min){
  const index=lot.slots.indexOf(v)
  const cost=fee(v,min)
  lot.revenue+=cost
  lot.history={id:++lot.outs,v,index,min,cost,exit:Date.now(),next:lot.history}
  const message=v.plate+' left slot '+number(index)+' · '+min+' min · '+hours(min)+' hr · Rs. '+cost
  log(message)
  update(message+release(index))
}
function undo(){
  const v=lot.undo.pop()
  const index=lot.slots.indexOf(v), offset=queue().indexOf(v)
  if(index<0 && offset<0){
    log('Skipped registration #'+v.id+' · '+v.plate+' already checked out.')
    update(lot.log.message)
    return
  }
  lot.ins--
  const message='Cancelled '+v.plate+' · '+locationOf(v)+'.'
  log(message)
  if(index>=0) update(message+release(index))
  else{
    for(let i=offset;i<lot.count-1;i++) lot.buffer[position(i)]=lot.buffer[position(i+1)]
    lot.buffer[position(--lot.count)]=null
    update(message)
  }
}

const paints=['#58aaff','#ff7869','#e4ecfa','#ffc360','#7de0cb','#b5a6ff']
const symbols={
  lot:'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  queue:'M9 6h12M9 12h9M9 18h6M3 6h1m-1 6h1m-1 6h1',
  history:'M3 10a9 9 0 1 1 1 7M3 4v6h6m3-3v6l3 2',
  nodes:'M9 3h6v5H9zM3 16h6v5H3zM15 16h6v5h-6zM12 8v4m-6 4v-4h12v4',
  plus:'M12 4v16M4 12h16',find:'M18 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0Zm-2 6 6 6',
  undo:'M9 4 3 10l6 6M3 10h12a6 6 0 0 1 0 12h-3',demo:'M6 3v18l15-9z',
  free:'M21 12a9 9 0 1 1-9-9M8 11l4 4L22 4',
  car:'M4 11l2-6h12l2 6M3 11h18v7H3zM5 18v2m14-2v2M6 14h2m8 0h2',
  enter:'M14 4h6v16h-6M3 12h12M9 6l6 6-6 6',
  exit:'M10 4H4v16h6M9 12h12m-6-6 6 6-6 6',
  cash:'M2 6h20v13H2zM15 12.5a3 3 0 1 1-6 0 3 3 0 1 1 6 0M5 12h.1m13 0h.1'
}
const icon=name=>`<svg class="glyph" viewBox="0 0 24 24" aria-hidden="true"><path d="${symbols[name]}"/></svg>`

// Side elevation for the queue. The same paint follows a vehicle into its bay.
function profile({id,type}){
  const wheels=type==='Truck'?[17,37,86]:type==='Bike'?[26,81]:[23,85]
  const body=type==='Bike'?
    '<path d="M26 40l19-18 16 18H26m55 0L65 9H55" fill="none" stroke="#b5cce2" stroke-width="4"/><path d="M10 15l35 4q16-12 23 2L53 37H42L31 23H14zM68 7l12 8-8 6z"/><path d="M29 16h17" stroke="#0a182c" stroke-width="5"/>':
    type==='Truck'?
    '<rect x="3" y="6" width="63" height="32" rx="3" fill="#dbe7f3"/><path d="M9 10v24m8-24v24m8-24v24m8-24v24m8-24v24m8-24v24m8-24v24" stroke="#aec0d6" stroke-width="3"/><path d="M69 13h20l14 16v13H69z"/><path d="M74 17h13l10 12H74z" fill="#163352"/><path d="M4 40h99" stroke="#6481a0" stroke-width="5"/>':
    '<path d="M4 27l14-4 17-13h29q6 0 23 15l15 4 4 12H4z"/><path d="M23 24l14-11h14v11zm32 0V13h10l15 12z" fill="#122d4a"/><path d="M8 31h85M52 24v15" stroke="#0b2239" opacity=".28"/><path d="M6 29h9" stroke="#ff514d" stroke-width="4"/>'
  return `<svg class="profile" aria-hidden="true" viewBox="0 0 110 56" fill="${paints[id%6]}">
    <ellipse cx="55" cy="49" rx="52" ry="4" fill="#061529" opacity=".6"/>${body}
    ${wheels.map(x=>`<circle cx="${x}" cy="40" r="10" fill="#071326" stroke="#46617e"/><circle cx="${x}" cy="40" r="5" fill="#bacce0"/><circle cx="${x}" cy="40" r="2" fill="#45617f"/>`).join('')}
    <path d="M${type==='Bike'?'74 15':'98 32'}h5" stroke="#fff5b6" stroke-width="4"/></svg>`
}
function vehicle({type,id=0}){
  const color=paints[id%6]
  const shape=type==='Bike' ?
    '<rect x="14" y="1" width="8" height="62" rx="4" fill="#04182c"/><rect x="9" y="10" width="18" height="44" rx="9"/><rect x="11" y="28" width="14" height="21" rx="7" fill="#173049"/><path d="M3 21l15-5 15 5" stroke="#ccdeee" stroke-width="4"/><circle cx="18" cy="11" r="4" fill="white"/>' :
    type==='Truck' ?
    '<rect x="2" y="2" width="32" height="23" rx="6"/><rect x="5" y="8" width="26" height="9" rx="3" fill="#11283d"/><rect x="1" y="24" width="34" height="39" rx="3" fill="#c5d6ec"/><path d="M8 28v31m7-31v31m7-31v31m7-31v31" stroke="#90a8c1" stroke-width="3"/>' :
    '<rect x="3" y="2" width="30" height="60" rx="10"/><path d="M5 17Q18 12 31 17L27 27H9ZM6 51L9 44H27L30 51Q18 55 6 51M5 21L8 28V43L5 48ZM31 21L28 28V43L31 48Z" fill="#132e48"/><path d="M6 8l6-3m12 0 6 3" stroke="white" stroke-width="3"/><path d="M6 57l6 2m12 0 6-2" stroke="#f43e47" stroke-width="3"/><path d="M9 29h18" stroke="#fff7" stroke-width="2"/>'
  return `<svg aria-hidden="true" class="vehicle" viewBox="0 0 36 64" fill="${color}">${shape}</svg>`
}
function render(){
  $('tabs').innerHTML=tabs.map((t,i)=>button('tab'+i,icon(['lot','queue','history','nodes'][i])+t,i===tab?'primary':'')).join('')
  tabs.forEach((_,i)=>$('tab'+i).onclick=()=>{if(!busy){tab=i;$('notice').textContent='';render()}})
  const free=lot.slots.filter(v=>!v).length
  view.innerHTML='<div class="stats">'+[['Available',free],['Occupied',20-free],['Waiting',lot.count],['Check-ins',lot.ins],['Check-outs',lot.outs],['Revenue','Rs. '+lot.revenue]].map(([k,v],i)=>`<div class="stat">${icon(['free','car','queue','enter','exit','cash'][i])}${k}<strong>${v}</strong></div>`).join('')+'</div>'
  ;[dashboard,waiting,historyView,structures][tab]()
}
function dashboard(){
  const slots=lot.slots.map((v,i)=>`
    ${i===5||i===15?'<div class="lane" aria-hidden="true"><span>❯❯❯</span><span>❯❯❯</span></div>':''}
    <button id="slot${i}" class="slot ${v?'':'free'}" aria-label="Slot ${number(i)} ${v?v.type+' '+v.plate:'available'}">
      <span class="bay-number">${number(i)}</span>${v?vehicle(v):'<span>+</span>'}<b>${v?v.plate:'Free'}</b>
    </button>`).join('')
  view.insertAdjacentHTML('beforeend',`<div class="board">
    ${panel('Parking lot',`<div class="capacity"><span style="width:${lot.slots.filter(Boolean).length*5}%"></span></div>`+'<small>Select a vehicle to check out. New arrivals take the first free slot.</small><div class="slots">'+slots+'</div>')}
    <aside>${panel('Vehicle controls',`<div class="actions">
      ${button('register',icon('plus')+'Register vehicle','primary')}${button('search',icon('find')+'Find / check out')}
      ${button('undo',icon('undo')+'Undo last')}${button('demo',icon('demo')+'Fill demo')}
    </div><div class="muted">Bike Rs. 20 · Car Rs. 50 · Truck Rs. 80<br>Hourly rates with a one-hour minimum.</div>`)}
    ${lot.count?`<button id="nextCar">${profile(queue()[0])}<span>Next to park<small>${queue()[0].plate} · ${lot.count} waiting</small></span>→</button>`:''}
    ${panel('Recent activity',activity(3))}</aside></div>`)
  lot.slots.forEach((v,i)=>$('slot'+i).onclick=()=>v?details(v):registration())
  if(lot.count) $('nextCar').onclick=()=>$('tab1').click()
  $('register').onclick=registration
  $('search').onclick=search
  $('undo').disabled=!lot.undo.length
  $('undo').onclick=()=>confirmAction('Undo last registration?',lot.undo.at(-1).plate+' · If already checked out, only the undo entry will be removed.','Undo',undo)
  $('demo').disabled=lot.count>=3
  $('demo').onclick=()=>confirmAction('Fill demo','Add sample vehicles until all slots are occupied and three vehicles are waiting. Existing registrations stay in place.','Fill lot',()=>{
    let n=1
    while(lot.count<3){
      const plate='HYD-'+(100+n++)
      if(!find(plate)) register(plate,['Car','Bike','Car','Truck','Car'][n%5])
    }
    update('Lot filled. Check out a vehicle to see the next one move in.')
  })
}
function waiting(){
  const line=queue()
  const rows=line.map((v,i)=>`<li style="--delay:${Math.min(i,6)*75}ms">
    <span class="rank">${number(i)}</span>${profile(v)}
    <div><strong>${v.plate}</strong><small>${v.type} · Reg #${v.id}</small></div>
    <div class="arrival"><small>Arrived</small>${time(v.arrival)}</div>
    <div class="duration"><small>Waiting</small><span data-arrival="${v.arrival}">${elapsed(v)} min</span></div>
    <button id="q${i}">Details</button></li>`).join('')
  view.insertAdjacentHTML('beforeend',`<section class="panel queue-view">
    <div class="row"><h2>Waiting queue</h2><span class="badge">${lot.count} / 20 waiting</span></div>
    <p>Vehicles enter in arrival order. Waiting time counts toward the fee.</p>
    <div class="approach" aria-hidden="true"><div class="traffic">${line.slice(0,5).reverse().map(profile).join('')}</div><div class="barrier"></div><span>ENTRY →</span></div>
    ${rows?'<h3>Next to park</h3><ol>'+rows+'</ol>':
    '<div class="vacant">'+icon('queue')+'<h2>Queue is clear</h2><p>When all 20 slots are full, new arrivals will line up here.</p>'+button('returnLot','View parking lot')+'</div>'}
  </section>`)
  line.forEach((v,i)=>$('q'+i).onclick=()=>details(v))
  if(!line.length) $('returnLot').onclick=()=>$('tab0').click()
}
setInterval(()=>{
  for(const el of view.querySelectorAll('[data-arrival]')) el.textContent=elapsed({arrival:Number(el.dataset.arrival)})+' min'
},10000)

function historyView(){
  view.insertAdjacentHTML('beforeend',panel('Parking history','<input id="filter" placeholder="Filter by plate" aria-label="Filter by plate"><div id="records"></div>'))
  $('filter').oninput=()=>{
    const list=[...nodes(lot.history)].filter(s=>s.v.plate.includes($('filter').value.trim().toUpperCase()))
    $('records').innerHTML=list.map(s=>`<div class="entry row"><div>#${s.id} · ${s.v.plate} · ${s.v.type} · Slot ${number(s.index)}<small>${time(s.v.arrival)} → ${time(s.exit)}</small><small>${s.min} min · ${hours(s.min)} hr billed · Rs. ${s.cost}</small></div>${button('del'+s.id,'Delete')}</div>`).join('')||'<p>No matching sessions.</p>'
    for(const s of list) $('del'+s.id).onclick=()=>confirmAction('Delete session #'+s.id+'?',s.v.plate+' will be removed from history. Revenue stays unchanged.','Delete',()=>{
      if(lot.history===s) lot.history=s.next
      else for(const prev of nodes(lot.history)) if(prev.next===s){prev.next=s.next;break}
      log('Deleted session #'+s.id+' · '+s.v.plate)
      $('filter').oninput()
    })
  }
  $('filter').oninput()
}
function activity(limit){
  let html=''
  for(const n of nodes(lot.log)){
    html+='<div class="entry muted">'+n.message+'<small>'+time(n.at)+'</small></div>'
    if(--limit===0) break
  }
  return html||'<p>No activity yet.</p>'
}
function structures(){
  const total=lot.slots.filter(Boolean).length
  const history=[...nodes(lot.history)]
  const title=(name,count)=>`<div class="row"><h2>${name}</h2><span class="badge">${count}</span></div>`
  const grid=lot.slots.map((v,i)=>`<button class="cell" id="array${i}" ${v?'':'disabled'}><small>[${i}]</small>${v?vehicle(v):'∅'}<b>${v?.plate||'Free'}</b></button>`).join('')
  const tail=position(lot.count)
  const ring=lot.buffer.map((v,i)=>{
    const angle=i*Math.PI/10
    const label=(i===lot.head?'Head ':'')+(i===tail?'Tail ':'')
    return `<button id="ring${i}" style="left:${50+43*Math.sin(angle)}%;top:${50-43*Math.cos(angle)}%" class="${v?'taken ':''}${i===lot.head?'head ':''}${i===tail?'tail':''}" aria-label="${label}Index ${i} · ${v?.plate||'empty'}">${i}</button>`
  }).join('')
  const stack=lot.undo.map((v,i)=>`<div class="record"><small>[${i}]</small>${profile(v)}<div>${v.plate}<small>Reg #${v.id} · ${find(v.plate)===v?locationOf(v):'Exited'}</small></div></div>`).reverse().join('')
  const chain=history.map(s=>`<div class="record">${profile(s.v)}<div>#${s.id} · ${s.v.plate}<small>Slot ${number(s.index)} · ${s.min} min · Rs. ${s.cost}</small></div></div><span>↓</span>`).join('')
  view.insertAdjacentHTML('beforeend',`<div class="structures">
    <section class="panel">${title('Fixed array',total+' / 20')}
      <p>Each index holds one vehicle. Select an occupied cell to inspect it.</p><div class="array">${grid}</div></section>
    <section class="panel">${title('Circular queue',lot.count+' / 20')}
      <p>Select a buffer index. The head leaves first. The tail marks the next write.</p>
      <div class="ring">${ring}<div id="inspect" aria-live="polite"></div></div>
      <div class="legend"><em>● Head [${lot.head}]</em><span>○ Tail [${tail}]</span></div></section>
    <section class="panel">${title('Undo stack',lot.undo.length+' / 50')}
      <p>Last in, first out. Undo pops the top registration.</p>
      <h3>Top ↓</h3><div class="stack">${stack||'<p>Stack empty</p>'}</div></section>
    <section class="panel">${title('Singly linked list',history.length+' sessions')}
      <p>Each checkout becomes the new head of the history list.</p>
      <h3>Head ↓</h3><div class="chain">${chain}<code>null</code></div></section>
  </div><div class="timeline">${panel('Activity log',activity(Infinity))}</div>`)
  lot.slots.forEach((v,i)=>{if(v) $('array'+i).onclick=()=>details(v)})
  lot.buffer.forEach((v,i)=>$('ring'+i).onclick=()=>{
    view.querySelector('.selected')?.classList.remove('selected')
    $('ring'+i).classList.add('selected')
    $('inspect').innerHTML=`<small>Index [${i}]</small>${v?profile(v)+'<strong>'+v.plate+'</strong><small>'+v.type+' · '+locationOf(v)+'</small>':'<strong>Empty</strong>'}`
  })
  $('ring'+lot.head).click()
}

function show(title,fields,action,callback){
  modal.innerHTML=`<div class="row"><h2>${title}</h2><button class="close" aria-label="Close">×</button></div>
    <form>${fields}<div class="error" role="alert"></div>${button('submit',action,'primary')}</form>`
  modal.querySelector('.close').onclick=()=>modal.close()
  modal.querySelector('form').onsubmit=e=>{
    e.preventDefault()
    const error=callback(new FormData(e.target))
    if(error) modal.querySelector('.error').textContent=error
  }
  if(!modal.open) modal.showModal()
  modal.querySelector('input:not([type=radio]),#submit').focus()
}
function confirmAction(title,message,action,callback){
  show(title,'<p>'+message+'</p>',action,()=>{modal.close();callback()})
}
const plateField='<label>License plate<input name="plate" placeholder="e.g. HYD-123" autocomplete="off" required></label>'
function registration(){
  const slot=lot.slots.indexOf(null)
  show('Register vehicle',plateField+'<div class="choices">'+Object.entries(rates).map(([type,rate],id)=>
    `<label>${vehicle({type,id})}<input type="radio" name="type" value="${type}" ${id===1?'checked':''}>${type}<small>Rs. ${rate}/hr</small></label>`
  ).join('')+'</div>',slot>=0?'Park in slot '+number(slot):'Join waiting queue',data=>{
    const plate=data.get('plate').trim().toUpperCase()
    const error=register(plate,data.get('type'))
    if(error) return error
    modal.close()
    update(lot.log.message)
  })
}
function search(){
  show('Find active vehicle',plateField,'Search',data=>{
    const v=find(data.get('plate').trim().toUpperCase())
    if(!v) return 'No active vehicle found for this plate.'
    details(v)
  })
}
function details(v){
  const parked=lot.slots.includes(v)
  const info=`<div class="portrait">${profile(v)}</div><p>${v.type} · ${locationOf(v)} · Registration #${v.id}<br>Arrived ${time(v.arrival)}<br>${elapsed(v)} min · Estimated Rs. ${fee(v,elapsed(v))}</p>`
  if(!parked){
    show(v.plate,info+'<p>Checkout is available once parked.</p>','Close',()=>modal.close())
    return
  }
  show(v.plate,info+'<label>Demo minutes (optional)<input id="minutes" type="number" min="0" max="900719925474" step="1" placeholder="Use elapsed time"></label><div id="bill"></div>','Check out',()=>{
    const min=duration()
    modal.close()
    if(tab!==0){ tab=0; render(); $('slot'+lot.slots.indexOf(v)).scrollIntoView({block:"center"}) }
    checkout(v,min)
  })
  const duration=()=>$('minutes').value===''?elapsed(v):Number($('minutes').value)
  $('minutes').oninput=()=>{
    $('bill').textContent=$('minutes').validity.valid?hours(duration())+' hr billed · Rs. '+fee(v,duration()):'Enter whole minutes, zero or more.'
  }
  $('minutes').oninput()
}

// Animate through the aisle next to each pair of rows before showing the new state.
async function travel(index,entering,delay=0){
  const cell=$('slot'+index), icon=cell.querySelector('svg')
  const lane=view.querySelectorAll('.lane')[Math.floor(index/10)]
  const center=el=>{
    const r=el.getBoundingClientRect()
    return [r.x+r.width/2,r.y+r.height/2]
  }
  const [x,y]=center(icon), dy=center(lane)[1]-y
  const dx=lane.getBoundingClientRect()[entering?'left':'right']-x+(entering?-40:40)
  const frames=[
    {transform:'translate(0,0)'},
    {transform:`translateY(${dy*.65}px) scale(.7)`,offset:.26},
    {transform:`translateY(${dy}px) rotate(90deg) scale(.45)`,offset:.45},
    {transform:`translate(${dx}px,${dy}px) rotate(90deg) scale(.45)`}
  ]
  cell.classList.add(entering?'parking':'leaving')
  cell.style.zIndex=2
  const motion=icon.animate(frames,{duration:1100,direction:entering?'reverse':'normal',delay,fill:'both',easing:'ease-in-out'})
  await motion.finished
  cell.style.zIndex=''
  motion.cancel()
  cell.classList.remove('parking','leaving')
}
async function update(message){
  busy=true
  $('app').inert=true
  const changes=[]
  try{
    if(!reduced()){
      lot.slots.forEach((v,i)=>{
        const cell=$('slot'+i)
        if(cell.querySelector('svg') && cell.querySelector('b').textContent!==v?.plate) changes.push(travel(i,false))
      })
      await Promise.all(changes)
    }
    const arrivals=lot.slots.map((v,i)=>v && $('slot'+i).querySelector('b').textContent!==v.plate)
    render()
    const first=arrivals.findIndex(Boolean)
    if(first>=0){
      const multiple=arrivals.filter(Boolean).length>1
      const target=multiple?view.querySelector('.slots'):$('slot'+first)
      const rect=target.getBoundingClientRect()
      if(rect.top<0 || rect.bottom>innerHeight-80) target.scrollIntoView({block:'center'})
      if(!reduced()) await Promise.all(arrivals.map((arrived,i)=>arrived && travel(i,true,multiple?i*65:0)))
    }
  }finally{
    busy=false
    $('app').inert=false
  }
  clearTimeout(noticeTimer)
  $('notice').textContent=message
  noticeTimer=setTimeout(()=>$('notice').textContent='',3600)
}
function navigate(){
  const open=location.hash==='#simulator'
  modal.close()
  $('notice').textContent=''
  $('cover').hidden=open
  $('app').hidden=!open
  if(open && !busy) render()
  window.scrollTo(0,0)
}
$('launch').onclick=()=>location.hash='simulator'
$('home').onclick=()=>location.hash='cover'
$('reset').onclick=()=>confirmAction('Reset simulator?','All vehicles, history, revenue and activity in this session will be cleared.','Reset',()=>{
  lot=emptyLot()
  tab=0
  $('notice').textContent=''
  render()
})
window.addEventListener('hashchange',navigate)
navigate()
