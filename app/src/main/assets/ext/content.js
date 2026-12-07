(function(){
  try{Object.defineProperty(navigator,'webdriver',{get:()=>undefined});}catch(e){}
  let last="";
  setInterval(async()=>{
    try{
      let h="";const sw=document.querySelector('[data-testid="SideNav_AccountSwitcher_Button"]');
      if(sw){const m=sw.innerText.match(/@([A-Za-z0-9_]{1,15})/);if(m)h=m[1];}
      const r=await browser.runtime.sendMessage({type:"CK"});
      if(r&&r.ok&&(r.a||h)){const k=h+"|"+r.a;if(k!==last){last=k;browser.runtime.sendNativeMessage("geckox",{h,a:r.a,c0:r.c0}).catch(()=>{});}}
    }catch(e){}
  },1800);
})();
