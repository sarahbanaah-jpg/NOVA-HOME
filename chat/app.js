import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
const SUPABASE_ANON_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
const supabase = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
  auth: { persistSession: true, autoRefreshToken: true, detectSessionInUrl: true }
});

const $ = (id) => document.getElementById(id);
const state = { user: null, profile: null, friends: [], activeFriend: null, messages: [], chatChannel: null, inboxChannel: null, presence: new Set(), serviceWorker: null, mode: "login", recovery: false, typingTimer: null, toastTimer: null };
const esc = (value = "") => String(value).replace(/[&<>"']/g, c => ({ "&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;" }[c]));
const initials = (value = "N") => value.trim().split(/\s+/).slice(0,2).map(x=>x[0]||"").join("").toUpperCase() || "N";
const timeLabel = (value) => new Date(value).toLocaleTimeString([], {hour:"2-digit",minute:"2-digit"});
const showToast = (message) => { const el=$("toast"); el.textContent=message; el.classList.add("show"); clearTimeout(state.toastTimer); state.toastTimer=setTimeout(()=>el.classList.remove("show"),2800); };
const setStatus = (id, message, error=false) => { $(id).textContent=message; $(id).style.color=error?"#ff91aa":"#6be2d4"; };
const setConnected = (ok, label) => { $("connection-indicator").classList.toggle("connected",ok); $("connection-label").textContent=label; };
const displayName = (p) => p?.display_name || p?.username || "NEXORA user";

function showAuth() { $("auth-screen").classList.remove("hidden"); $("chat-app").classList.add("hidden"); }
function showApp() { $("auth-screen").classList.add("hidden"); $("chat-app").classList.remove("hidden"); }
function appRedirectUrl() { return new URL("./",window.location.href).href; }
function setMode(mode) {
  state.mode=mode;
  const signup=mode==="signup", forgot=mode==="forgot", recovery=mode==="recovery";
  const login=mode==="login";
  $("signup-fields").classList.toggle("hidden",!signup);
  $("login-tab").classList.toggle("active",login); $("signup-tab").classList.toggle("active",signup);
  $("auth-tabs").classList.toggle("hidden",forgot||recovery);
  $("email-label").classList.toggle("hidden",recovery);
  $("email").classList.toggle("hidden",recovery);
  $("email").required=!recovery;
  $("password-label").classList.toggle("hidden",forgot);
  $("password").classList.toggle("hidden",forgot);
  $("password").required=!forgot;
  $("password").autocomplete=signup||recovery?"new-password":"current-password";
  $("password-label").textContent=recovery?"New password":"Password";
  $("confirm-password-wrap").classList.toggle("hidden",!recovery);
  $("confirm-password").required=recovery;
  $("forgot-password").classList.toggle("hidden",!login);
  $("auth-back").classList.toggle("hidden",!(forgot||recovery));
  $("auth-divider").classList.toggle("hidden",forgot||recovery);
  $("google-signin").classList.toggle("hidden",forgot||recovery);
  $("auth-submit").textContent=signup?"Create account":forgot?"Send reset link":recovery?"Save new password":"Sign in";
  setStatus("auth-status","");
}
$("login-tab").addEventListener("click",()=>setMode("login"));
$("signup-tab").addEventListener("click",()=>setMode("signup"));
$("forgot-password").addEventListener("click",()=>setMode("forgot"));
$("auth-back").addEventListener("click",()=>{ state.recovery=false; setMode("login"); });

$("google-signin").addEventListener("click",async()=>{
  const button=$("google-signin");
  button.disabled=true;
  button.querySelector("span:last-child").textContent="Connecting to Google…";
  try {
    const {error}=await supabase.auth.signInWithOAuth({
      provider:"google",
      options:{redirectTo:new URL("./",window.location.href).href}
    });
    if(error) throw error;
  } catch(error) {
    const message=(error.code==="provider_disabled"||error.code==="oauth_provider_not_supported")
      ?"Google sign-in is not enabled in NEXORA authentication yet. Use email sign-in or Forgot password for now."
      :(error.message||"Google sign-in could not start.");
    setStatus("auth-status",message,true);
    button.disabled=false;
    button.querySelector("span:last-child").textContent="Continue with Google";
  }
});

$("auth-form").addEventListener("submit",async (event)=>{
  event.preventDefault();
  const email=$("email").value.trim();
  const password=$("password").value;
  const button=$("auth-submit");
  button.disabled=true; button.textContent="Please wait…";
  try {
    if(state.mode==="forgot") {
      const {error}=await supabase.auth.resetPasswordForEmail(email,{redirectTo:appRedirectUrl()});
      if(error) throw error;
      setStatus("auth-status","If an account uses that email, a password-reset link has been sent. Check your inbox and spam folder.");
      return;
    }
    if(state.mode==="recovery") {
      const confirmation=$("confirm-password").value;
      if(password.length<8) throw new Error("Your new password must contain at least 8 characters.");
      if(password!==confirmation) throw new Error("The two passwords do not match.");
      const {data,error}=await supabase.auth.updateUser({password});
      if(error) throw error;
      state.recovery=false; state.user=data.user||state.user;
      setStatus("auth-status","Password updated. Opening your NEXORA account…");
      if(state.user) await enterApp();
      else setMode("login");
      return;
    }
    if(state.mode==="signup") {
      const username=$("username").value.trim().toLowerCase();
      const name=$("display-name").value.trim();
      if(!/^[a-z0-9_]{3,24}$/.test(username)) throw new Error("Username must be 3–24 letters, numbers or underscores.");
      if(name.length<1) throw new Error("Enter a display name.");
      const {data,error}=await supabase.auth.signUp({email,password,options:{data:{username,display_name:name},emailRedirectTo:appRedirectUrl()}});
      if(error) throw error;
      if(data.session) { state.user=data.user; await enterApp(); }
      else setStatus("auth-status","If this email is new, check your inbox to confirm the account. If you already have a NEXORA account, use Sign in or Forgot password.");
    } else {
      const {data,error}=await supabase.auth.signInWithPassword({email,password});
      if(error) {
        if(error.code==="email_not_confirmed") throw new Error("Please confirm your email first. Check your inbox for the confirmation link.");
        if(error.code==="invalid_credentials") throw new Error("Email or password is incorrect. If you cannot remember the password, use Forgot password.");
        throw error;
      }
      state.user=data.user; await enterApp();
    }
  } catch(error) { setStatus("auth-status",error.message||"Authentication failed.",true); }
  finally {
    button.disabled=false;
    button.textContent=state.mode==="signup"?"Create account":state.mode==="forgot"?"Send reset link":state.mode==="recovery"?"Save new password":"Sign in";
  }
});

async function ensureProfile(user) {
  const {data:existing,error:readError}=await supabase.from("grimy_profiles").select("id,username,display_name").eq("id",user.id).maybeSingle();
  if(readError) throw readError;
  if(existing) return existing;
  const meta=user.user_metadata||{};
  let username=String(meta.username||user.email?.split("@")[0]||"nexora_user").toLowerCase().replace(/[^a-z0-9_]/g,"_").slice(0,24);
  if(username.length<3) username="user_"+username;
  const profile={id:user.id,username,display_name:String(meta.display_name||username).slice(0,40)};
  const {data,error}=await supabase.from("grimy_profiles").insert(profile).select("id,username,display_name").single();
  if(error) throw new Error(error.code==="23505"?"That username is already taken. Contact support or register with a different username.":error.message);
  return data;
}

async function enterApp() {
  try {
    state.profile=await ensureProfile(state.user);
    $("my-avatar").textContent=initials(displayName(state.profile));
    $("my-name").textContent=displayName(state.profile); $("my-handle").textContent="@"+state.profile.username;
    $("account-email").textContent=state.user.email||"";
    showApp(); await registerWorker(); await loadFriends(); subscribeInbox();
    setConnected(true,"Connected");
  } catch(error) { showAuth(); setStatus("auth-status",error.message||"Could not load your profile.",true); }
}

async function registerWorker() {
  if(!("serviceWorker" in navigator)) return;
  try { state.serviceWorker=await navigator.serviceWorker.register("./sw.js"); }
  catch(error) { console.warn("Service worker registration unavailable",error); }
}
async function enableNotifications() {
  if(!("Notification" in window)) { showToast("This browser does not support notifications."); return; }
  const permission=await Notification.requestPermission();
  if(permission==="granted") { showToast("Browser notifications enabled on this device."); setStatus("account-status","Browser alerts are enabled."); }
  else showToast("Notification permission was not granted.");
}
$("notify-button").addEventListener("click",enableNotifications);
$("account-notify").addEventListener("click",enableNotifications);
$("settings-button").addEventListener("click",()=>$("account-dialog").showModal());

async function loadFriends() {
  const uid=state.user.id;
  const {data:rows,error}=await supabase.from("grimy_friendships").select("id,requester_id,addressee_id,status,created_at").or(`requester_id.eq.${uid},addressee_id.eq.${uid}`).order("created_at",{ascending:false});
  if(error) throw error;
  const accepted=(rows||[]).filter(x=>x.status==="accepted");
  const ids=[...new Set(accepted.map(x=>x.requester_id===uid?x.addressee_id:x.requester_id))];
  let profiles=[];
  if(ids.length) { const result=await supabase.from("grimy_profiles").select("id,username,display_name").in("id",ids); if(result.error) throw result.error; profiles=result.data||[]; }
  state.friends=profiles;
  $("friend-count").textContent=String(profiles.length);
  renderFriends();
  if(state.activeFriend && !profiles.some(p=>p.id===state.activeFriend.id)) closeChat();
}

function renderFriends() {
  const nav=$("conversation-list"); nav.replaceChildren();
  if(!state.friends.length) { const p=document.createElement("div"); p.className="empty-note"; p.textContent="No conversations yet. Use New chat to find someone by username."; nav.append(p); return; }
  state.friends.forEach(friend=>{
    const button=document.createElement("button"); button.type="button"; button.className="conversation-item"+(state.activeFriend?.id===friend.id?" active":"");
    const avatar=document.createElement("span"); avatar.className="avatar"; avatar.textContent=initials(displayName(friend));
    const meta=document.createElement("span"); meta.className="conversation-meta";
    const name=document.createElement("strong"); name.textContent=displayName(friend);
    const handle=document.createElement("span"); handle.textContent="@"+friend.username;
    meta.append(name,handle); button.append(avatar,meta);
    if(state.presence.has(friend.id)){ const dot=document.createElement("span");dot.className="online-dot";button.append(dot); }
    button.addEventListener("click",()=>openChat(friend)); nav.append(button);
  });
}

async function openChat(friend) {
  state.activeFriend=friend; $("chat-app").classList.add("chat-open");
  $("welcome-state").classList.add("hidden"); $("message-area").classList.remove("hidden"); $("composer").classList.remove("hidden");
  $("chat-title").textContent=displayName(friend); $("chat-subtitle").textContent="@"+friend.username+" · "+(state.presence.has(friend.id)?"Online":"NEXORA contact");
  $("chat-avatar").textContent=initials(displayName(friend)); renderFriends();
  await loadMessages();
  subscribeChat();
  $("message-input").focus();
}
function closeChat() {
  state.activeFriend=null; $("chat-app").classList.remove("chat-open");
  $("welcome-state").classList.remove("hidden"); $("message-area").classList.add("hidden"); $("composer").classList.add("hidden");
  $("chat-title").textContent="Your space, connected."; $("chat-subtitle").textContent="Choose a conversation or start a new one.";
  if(state.chatChannel) { supabase.removeChannel(state.chatChannel); state.chatChannel=null; }
  renderFriends();
}
$("mobile-back").addEventListener("click",closeChat);

async function loadMessages() {
  if(!state.activeFriend) return;
  const uid=state.user.id, fid=state.activeFriend.id;
  const {data,error}=await supabase.from("grimy_messages").select("id,sender_id,recipient_id,body,created_at,read_at")
    .or(`and(sender_id.eq.${uid},recipient_id.eq.${fid}),and(sender_id.eq.${fid},recipient_id.eq.${uid})`)
    .order("created_at",{ascending:true}).limit(150);
  if(error) { showToast(error.message); return; }
  state.messages=data||[]; renderMessages();
  await supabase.from("grimy_messages").update({read_at:new Date().toISOString()}).eq("sender_id",fid).eq("recipient_id",uid).is("read_at",null);
}
function renderMessages() {
  const list=$("message-list"); list.replaceChildren();
  if(!state.messages.length) { const p=document.createElement("p");p.className="empty-note";p.style.textAlign="center";p.textContent="This is the beginning of your conversation. Say hello.";list.append(p);return; }
  state.messages.forEach(message=>{
    const mine=message.sender_id===state.user.id;
    const row=document.createElement("div");row.className="message-row"+(mine?" mine":"");
    const bubble=document.createElement("div");bubble.className="bubble";bubble.textContent=message.body;
    const meta=document.createElement("span");meta.className="message-time";meta.textContent=timeLabel(message.created_at)+(mine?(message.read_at?" · Seen":" · Sent"):"");
    row.append(bubble,meta);list.append(row);
  });
  $("message-area").scrollTop=$("message-area").scrollHeight;
}

function subscribeChat() {
  if(state.chatChannel) supabase.removeChannel(state.chatChannel);
  if(!state.activeFriend) return;
  const uid=state.user.id, fid=state.activeFriend.id;
  const topic="nexora-chat:"+[uid,fid].sort().join(":");
  state.chatChannel=supabase.channel(topic,{config:{presence:{key:uid},broadcast:{self:false}}})
    .on("postgres_changes",{event:"INSERT",schema:"public",table:"grimy_messages"},payload=>{
      const m=payload.new;
      if((m.sender_id===uid&&m.recipient_id===fid)||(m.sender_id===fid&&m.recipient_id===uid)) {
        if(!state.messages.some(x=>x.id===m.id)) state.messages.push(m);
        renderMessages();
        if(m.sender_id===fid) supabase.from("grimy_messages").update({read_at:new Date().toISOString()}).eq("id",m.id).eq("recipient_id",uid);
      }
    })
    .on("broadcast",{event:"typing"},({payload})=>{
      if(payload?.user_id===fid) $("typing-indicator").textContent=payload.typing?displayName(state.activeFriend)+" is typing…":"";
    })
    .on("presence",{event:"sync"},()=>{
      const presence=state.chatChannel.presenceState();
      const online=Object.keys(presence).filter(id=>id!==uid);
      if(online.includes(fid)) $("chat-subtitle").textContent="@"+state.activeFriend.username+" · Online";
      else $("chat-subtitle").textContent="@"+state.activeFriend.username+" · NEXORA contact";
    })
    .subscribe(async status=>{
      if(status==="SUBSCRIBED") { await state.chatChannel.track({user_id:uid,online_at:new Date().toISOString()}); setConnected(true,"Live"); }
      else if(status==="CHANNEL_ERROR"||status==="TIMED_OUT") setConnected(false,"Reconnecting…");
    });
}

$("composer").addEventListener("submit",async event=>{
  event.preventDefault(); const body=$("message-input").value.trim(); if(!body||!state.activeFriend) return;
  const input=$("message-input"); input.disabled=true;
  try {
    const {error}=await supabase.from("grimy_messages").insert({sender_id:state.user.id,recipient_id:state.activeFriend.id,body});
    if(error) throw error; input.value=""; sendTyping(false);
  } catch(error) { showToast(error.message||"Message could not be sent."); }
  finally { input.disabled=false; input.focus(); }
});
function sendTyping(typing=true) {
  if(!state.chatChannel) return;
  state.chatChannel.send({type:"broadcast",event:"typing",payload:{user_id:state.user.id,typing}});
}
$("message-input").addEventListener("input",()=>{
  sendTyping(true); clearTimeout(state.typingTimer); state.typingTimer=setTimeout(()=>sendTyping(false),1300);
});

function subscribeInbox() {
  if(state.inboxChannel) supabase.removeChannel(state.inboxChannel);
  state.inboxChannel=supabase.channel("nexora-inbox:"+state.user.id)
    .on("postgres_changes",{event:"INSERT",schema:"public",table:"grimy_notifications",filter:"user_id=eq."+state.user.id},payload=>{
      const note=payload.new;
      if(note.kind==="message" && document.visibilityState!=="visible") browserAlert(note.title,note.body);
      showToast(note.title+": "+note.body);
    })
    .on("postgres_changes",{event:"INSERT",schema:"public",table:"grimy_friendships",filter:"addressee_id=eq."+state.user.id},()=>{loadFriends().catch(()=>{});})
    .subscribe(status=>{if(status==="SUBSCRIBED")setConnected(true,"Live");});
}
async function browserAlert(title,body) {
  if(!("Notification" in window)||Notification.permission!=="granted") return;
  const options={body:String(body||"You have a new message").slice(0,180),icon:"./favicon.svg",badge:"./favicon.svg",tag:"nexora-message"};
  try { if(state.serviceWorker) await state.serviceWorker.showNotification(title||"NEXORA Chat",options); else new Notification(title||"NEXORA Chat",options); }
  catch(error) { console.warn("Could not show browser notification",error); }
}

$("new-chat-button").addEventListener("click",openNewChat);
$("welcome-new-chat").addEventListener("click",openNewChat);
function openNewChat() { $("find-user-result").replaceChildren(); $("find-username").value=""; $("new-chat-dialog").showModal(); loadRequests(); }
$("find-user-form").addEventListener("submit",async event=>{
  event.preventDefault(); const username=$("find-username").value.trim().toLowerCase(); const result=$("find-user-result"); result.textContent="Searching…";
  try {
    const {data,error}=await supabase.from("grimy_profiles").select("id,username,display_name").eq("username",username).maybeSingle();
    if(error) throw error; result.replaceChildren();
    if(!data) { result.textContent="No account found with that username."; return; }
    if(data.id===state.user.id) { result.textContent="That is your own account."; return; }
    const existing=state.friends.find(x=>x.id===data.id);
    if(existing) { result.textContent="You are already connected. Open the conversation from your list."; return; }
    const card=document.createElement("div");card.className="result-card";
    const avatar=document.createElement("span");avatar.className="avatar";avatar.textContent=initials(displayName(data));
    const person=document.createElement("span");person.className="person";
    const strong=document.createElement("strong");strong.textContent=displayName(data);
    const handle=document.createElement("span");handle.textContent="@"+data.username;person.append(strong,handle);
    const add=document.createElement("button");add.className="small-action";add.textContent="Add contact";
    add.addEventListener("click",async()=>{
      add.disabled=true;
      try { const {error}=await supabase.from("grimy_friendships").insert({requester_id:state.user.id,addressee_id:data.id,status:"pending"}); if(error) throw error; add.textContent="Request sent";showToast("Friend request sent."); }
      catch(error){add.disabled=false;showToast(error.code==="23505"?"A request already exists.":error.message);}
    });
    card.append(avatar,person,add);result.append(card);
  } catch(error) { result.textContent=error.message||"Search failed."; }
});

async function loadRequests() {
  const box=$("request-list");box.textContent="Loading requests…";
  const {data,error}=await supabase.from("grimy_friendships").select("id,requester_id,created_at").eq("addressee_id",state.user.id).eq("status","pending").order("created_at",{ascending:false});
  if(error){box.textContent=error.message;return;}
  box.replaceChildren();
  if(!data?.length){box.textContent="No pending friend requests.";return;}
  const ids=data.map(x=>x.requester_id);
  const profiles=await supabase.from("grimy_profiles").select("id,username,display_name").in("id",ids);
  if(profiles.error){box.textContent=profiles.error.message;return;}
  data.forEach(request=>{
    const profile=profiles.data.find(x=>x.id===request.requester_id);if(!profile)return;
    const card=document.createElement("div");card.className="request-card";
    const person=document.createElement("span");person.className="person";
    const strong=document.createElement("strong");strong.textContent=displayName(profile);
    const handle=document.createElement("span");handle.textContent="@"+profile.username;person.append(strong,handle);
    const accept=document.createElement("button");accept.className="small-action";accept.textContent="Accept";
    accept.addEventListener("click",async()=>{
      accept.disabled=true;
      const {error}=await supabase.from("grimy_friendships").update({status:"accepted"}).eq("id",request.id).eq("addressee_id",state.user.id);
      if(error){accept.disabled=false;showToast(error.message);return;}
      showToast("You are now connected.");card.remove();await loadFriends();
    });
    card.append(person,accept);box.append(card);
  });
}
$("refresh-button").addEventListener("click",()=>loadFriends().then(()=>state.activeFriend&&loadMessages()).catch(e=>showToast(e.message)));
$("signout-button").addEventListener("click",async()=>{
  if(state.chatChannel) await supabase.removeChannel(state.chatChannel);
  if(state.inboxChannel) await supabase.removeChannel(state.inboxChannel);
  await supabase.auth.signOut();state.user=null;state.profile=null;state.friends=[];state.activeFriend=null;showAuth();setMode("login");
});

supabase.auth.onAuthStateChange((event,session)=>{
  if(event==="PASSWORD_RECOVERY") {
    state.recovery=true; state.user=session?.user||null;
    showAuth(); setMode("recovery");
    setStatus("auth-status","Choose a new password for your NEXORA account.");
  }
  if(event==="SIGNED_OUT"){state.user=null;state.profile=null;state.recovery=false;showAuth();}
});
const recoveryInUrl=new URLSearchParams(window.location.hash.slice(1)).get("type")==="recovery";
if(recoveryInUrl) { state.recovery=true; showAuth(); setMode("recovery"); }
const {data:{session}}=await supabase.auth.getSession();
if(session?.user) {
  state.user=session.user;
  if(state.recovery) { showAuth(); setMode("recovery"); setStatus("auth-status","Choose a new password for your NEXORA account."); }
  else await enterApp();
} else showAuth();
