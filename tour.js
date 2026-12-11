const scenes = [
  ['dashboard','Guardian dashboard','Start with the shield.','Open the dashboard and switch on Master Shield. Check the module list to see which protections still need setup.','Master Shield','Check module status'],
  ['launcher','Child launcher','Choose their apps.','Pick the apps your child can open. Turn on Child Launcher to give them a home screen with those choices.','Choose allowed apps','Turn on Child Launcher'],
  ['web','Web filter','Check a site before it opens.','Start the web filter and allow the local VPN connection. Use the domain checker to see whether a site is covered.','Start filter','Check domain'],
  ['dashboard','In-app protection','Look out for unsafe posts.','Enable the accessibility shield in Android settings. As your child scrolls supported apps, MINOR checks for explicit content and can cover it and leave the post.','Enable accessibility','Review the protection feed'],
  ['eye','Eye Care','Give the screen some space.','Start Eye Care and allow camera access. When the phone looks closer than 30 cm, a reminder asks your child to move it back.','Start Eye Care','Move the phone back'],
  ['ear','Ear Care','Keep the volume in check.','Choose a headphone volume ceiling and a listening break interval. Turn on automatic lowering to bring loud audio back to your limit.','Set volume ceiling','Set break reminder'],
  ['time','Screen time','Make time for a break.','Set a daily allowance or choose a limit for one app. MINOR tracks use and steps in when the time runs out.','Set daily allowance','Choose an app limit'],
  ['security','Guardian security','Keep settings in your hands.','Use a guardian PIN to protect your controls. Open Security to review wrong-PIN attempts and see whether device protection is active.','Use a guardian PIN','Review security status']
];
const $ = id => document.getElementById(id);
const label = n => String(n + 1).padStart(2, '0');
const stars = document.querySelector('.stars');
for (let n = 1; n <= 95; n++) {
  const dot = document.createElement('i');
  const size = n % 11 === 0 ? 2 : 1;
  dot.style.cssText = 'left:'+((n*137.51)%100)+'%;top:'+((n*n*1.77)%100)+'%;width:'+size+'px;height:'+size+'px;opacity:'+(0.17+n%5/9)+';animation-delay:-'+n%6+'s';
  stars.append(dot);
}
function steps(scene) {
  const group = document.createElement('div');
  group.className = 'steps';
  for (const cue of scene.slice(4)) {
    const item = document.createElement('span');
    item.textContent = cue;
    group.append(item);
  }
  return group;
}
scenes.forEach((scene,n) => {
  const chapter = document.createElement('article');
  chapter.className = 'chapter';
  chapter.innerHTML = '<small>'+label(n)+' / '+scene[1].toUpperCase()+'</small><h3>'+scene[2]+'</h3><p>'+scene[3]+'</p>';
  chapter.append(steps(scene));
  $('chapters').append(chapter);
});
const motionPreference = matchMedia('(prefers-reduced-motion: reduce)');

if ('IntersectionObserver' in window) {
  const entrances = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      entry.target.classList.add('rise-in');
      entrances.unobserve(entry.target);
    }
  }, { rootMargin: '0px 0px -8% 0px' });
  document.querySelectorAll('.tour > h2, .chapter, .release > h2').forEach(item => entrances.observe(item));
}
// Optical focus points in the original Android captures, as percentages.
const controls = [
  [[40,29], [49,40]], // Master Shield, module status
  [[12,37], [25,26]], // App selection, Save selected apps
  [[19,72], [49,92]], // Start filter, domain checker
  [[52,38], [24,55]], // Social shield status, visual blocks
  [[11,55], [23,62]], // Camera consent, Start Eye Care
  [[61,77], [25,88]], // Volume ceiling, break interval
  [[38,43], [44,59]], // Daily allowance, per-app limit
  [[49,33], [49,29]]  // Intruder attempts, device protection
];
const chapters = [...document.querySelectorAll('.chapter')];
const screenCamera = document.querySelector('#screen .tour-camera');
const touchRing = screenCamera.querySelector('.touch-ring');
const photos = new Map();
for (const image of screenCamera.querySelectorAll('img[data-screen]')) {
  photos.set(image.dataset.screen, image);
  image.addEventListener('load', requestSync);
}
let visiblePhoto = screenCamera.querySelector('img:not([hidden])');
const clamp = value => Math.max(0, Math.min(1, value));
function smooth(value) {
  const t = clamp(value);
  return t*t*(3-2*t);
}
function paintFrame(index, progress) {
  const photo = photos.get(scenes[index][0]);
  if (!photo.complete || !photo.naturalWidth) return false;
  if (visiblePhoto !== photo) {
    visiblePhoto.hidden = true;
    photo.hidden = false;
    visiblePhoto = photo;
  }
  const [start, end] = controls[index];
  const pan = smooth((progress-.22)/.54);
  const x = start[0] + (end[0]-start[0])*pan;
  const y = start[1] + (end[1]-start[1])*pan;
  const zoom = smooth(progress/.25)*(1-smooth((progress-.77)/.23));
  screenCamera.style.transformOrigin = x+'% '+y+'%';
  screenCamera.style.transform = 'scale('+(1+.16*zoom)+')';
  const pulse = Math.max(0, 1-Math.abs(progress-.22)/.13, 1-Math.abs(progress-.76)/.13);
  touchRing.style.cssText = 'left:'+x+'%;top:'+y+'%;opacity:'+smooth(pulse)+';transform:translate(-50%,-50%) scale('+(1.5-.6*pulse)+')';
  return true;
}
let active = -1;
function syncStage() {
  const anchor = innerHeight*(innerWidth <= 760 ? .78 : .5);
  let n = 0;
  chapters.forEach((chapter,index) => {
    if (chapter.getBoundingClientRect().top <= anchor) n = index;
  });
  const box = chapters[n].getBoundingClientRect();
  const progress = Math.max(0,Math.min(1,(anchor-box.top)/box.height));
  if (!paintFrame(n, motionPreference.matches ? 0 : progress)) return;
  $('fill').style.transform = 'scaleX('+progress+')';
  const cue = scenes[n][progress < .5 ? 4 : 5];
  if ($('cue').textContent !== cue) $('cue').textContent = cue;
  if (active === n) return;
  active = n;
  $('credit').textContent = label(n)+' / 08  ·  '+scenes[n][1];
}
let scheduled = false;
function requestSync() {
  if (scheduled) return;
  scheduled = true;
  requestAnimationFrame(() => { scheduled = false; syncStage(); });
}
addEventListener('scroll',requestSync,{passive:true});
addEventListener('resize',requestSync);
motionPreference.addEventListener('change', requestSync);
syncStage();

const film = $('film');
const sceneSeconds = 7;
function filmScene() {
  return Math.min(scenes.length - 1, Math.floor(film.currentTime / sceneSeconds));
}
function updatePlayer() {
  const index = filmScene();
  $('counter').textContent = label(index) + ' / 08';
  $('prev').disabled = index === 0;
  $('next').disabled = index === scenes.length - 1;
}
$('play').onclick = () => {
  $('movie').showModal();
  film.currentTime = 0;
  updatePlayer();
  film.play().catch(() => { /* The native play button remains available. */ });
};
$('close').onclick = () => {
  film.pause();
  $('movie').close();
};
$('movie').onclose = () => film.pause();
film.addEventListener('timeupdate', updatePlayer);
$('prev').onclick = () => { film.currentTime = Math.max(0, filmScene()-1) * sceneSeconds; };
$('next').onclick = () => { film.currentTime = Math.min(scenes.length-1, filmScene()+1) * sceneSeconds; };
