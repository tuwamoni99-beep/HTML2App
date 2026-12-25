(function(){
const originalOpenPerson=window.openPerson;
window.openPerson=function(type){originalOpenPerson();if(type){document.getElementById('ptype').value=type;}};
window.render=function(){
document.getElementById('store').value=db.store||'বিসমিল্লাহ স্টোর';
sums();
const q=document.getElementById('search').value.toLowerCase();
function card(p){return '<div class="item"><div class="itemtop"><div><b>'+esc(p.name)+'</b><div class="muted">'+esc(p.phone)+'</div></div><b class="'+(balance(p.id)>=0?'red':'green')+'">'+money(Math.abs(balance(p.id)))+(balance(p.id)>=0?' পাবো':' দেবো')+'</b></div><div class="actions"><button onclick="openLedger('+JSON.stringify(p.id)+')">খাতা খুলুন</button><button class="secondary" onclick="shareBalance('+JSON.stringify(p.id)+')">রসিদ পাঠান</button></div></div>';}
const customers=db.people.filter(p=>p.type==='customer'&&(p.name+p.phone).toLowerCase().includes(q));
const suppliers=db.people.filter(p=>p.type==='supplier'&&(p.name+p.phone).toLowerCase().includes(q));
document.getElementById('customers').innerHTML=customers.map(card).join('')||'<p class="note">কোনো কাস্টমার যোগ করা হয়নি।</p>';
document.getElementById('suppliers').innerHTML=suppliers.map(card).join('')||'<p class="note">কোনো সাপ্লায়ার যোগ করা হয়নি।</p>';
renderCash();renderReport();renderProducts();fillTradeSelects();renderTradeHistory();
};
window.render();
})();