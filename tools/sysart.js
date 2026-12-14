// ECLIPSE system art: original drawings, no logos. Each fn(b,d,l) draws in a 200x200 box.
const dots=(pts,r,f,o=1)=>pts.map(([x,y])=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${f}" opacity="${o}"/>`).join('');
const dpad=(x,y,s,f,o=.7)=>`<path d="M${x-s} ${y-s/3}h${s*2/3}v-${s*2/3}h${s*2/3}v${s*2/3}h${s*2/3}v${s*2/3}h-${s*2/3}v${s*2/3}h-${s*2/3}v-${s*2/3}h-${s*2/3}z" fill="${f}" opacity="${o}"/>`;
const A={
ps2:(b,d,l)=>`<g transform="translate(100 102) rotate(-7)">
  <rect x="-78" y="-34" width="156" height="58" rx="5" fill="${b}"/>
  ${[...Array(7)].map((_,i)=>`<rect x="-72" y="${-28+i*7.4}" width="46" height="3.6" rx="1.8" fill="${d}" opacity=".45"/>`).join('')}
  <rect x="-20" y="-34" width="3" height="58" fill="${d}" opacity=".18"/>
  <rect x="-78" y="24" width="156" height="18" rx="4" fill="${l}" opacity=".95"/><rect x="-78" y="24" width="156" height="18" rx="4" fill="${d}" opacity=".12"/>
  <rect x="-8" y="30" width="70" height="3.5" rx="1.7" fill="${d}" opacity=".55"/>
  <rect x="-70" y="29" width="10" height="7" rx="1.5" fill="${d}" opacity=".45"/><rect x="-56" y="29" width="10" height="7" rx="1.5" fill="${d}" opacity=".45"/>
  <circle cx="70" cy="32" r="3" fill="#59b8ff"/><circle cx="70" cy="32" r="6" fill="#59b8ff" opacity=".25"/>
 </g>`,
ps3:(b,d,l)=>`<g transform="translate(100 104)">
  <path d="M-74 -30 Q0 -58 74 -30 L74 30 Q0 50 -74 30Z" fill="${b}"/>
  <path d="M-74 -30 Q0 -58 74 -30 L74 -18 Q0 -44 -74 -18Z" fill="${l}" opacity=".9"/>
  <path d="M-60 8 Q0 -6 60 8" stroke="${d}" stroke-width="3" fill="none" opacity=".45"/>
  <circle cx="58" cy="-8" r="3" fill="#59b8ff"/></g>`,
ps4:(b,d,l)=>`<g transform="translate(100 104)">
  <path d="M-86 2 L-6 -38 L86 -8 L6 32Z" fill="${b}"/>
  <path d="M-86 2 L6 32 L6 46 L-86 16Z" fill="${d}" opacity=".55"/>
  <path d="M6 32 L86 -8 L86 6 L6 46Z" fill="${d}" opacity=".8"/>
  <path d="M-86 9 L6 39" stroke="#3d9bff" stroke-width="2.6" opacity=".95"/>
  <path d="M-46 -18 L46 12" stroke="${d}" stroke-width="2.5" opacity=".18"/>
  <path d="M-6 -38 L-46 -18 L46 12 L86 -8Z" fill="${l}" opacity=".55"/></g>`,
windows:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-70" y="-56" width="104" height="72" rx="6" fill="${b}"/>
  <rect x="-63" y="-49" width="90" height="56" rx="3" fill="${d}" opacity=".55"/>
  <rect x="-55" y="-40" width="44" height="6" rx="3" fill="${l}" opacity=".8"/><rect x="-55" y="-28" width="64" height="6" rx="3" fill="${l}" opacity=".5"/><rect x="-55" y="-16" width="34" height="6" rx="3" fill="${l}" opacity=".5"/>
  <rect x="-26" y="16" width="16" height="18" fill="${b}"/><rect x="-46" y="32" width="56" height="8" rx="4" fill="${b}"/>
  <rect x="42" y="-50" width="34" height="96" rx="5" fill="${b}"/>
  <rect x="48" y="-42" width="22" height="5" rx="2" fill="${d}" opacity=".4"/><rect x="48" y="-32" width="22" height="5" rx="2" fill="${d}" opacity=".4"/>
  <circle cx="59" cy="30" r="5" fill="${l}"/>
  <rect x="-60" y="46" width="92" height="10" rx="4" fill="${l}" opacity=".85"/></g>`,
steam:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-44" y="-70" width="70" height="92" rx="6" fill="${d}" opacity=".45" transform="rotate(-10)"/>
  <rect x="-30" y="-74" width="70" height="92" rx="6" fill="${l}" opacity=".7" transform="rotate(6)"/>
  <path d="M-72 18 C-72 -2 -56 -10 -40 -10 L40 -10 C56 -10 72 -2 72 18 L76 46 C78 62 60 70 48 58 L36 46 L-36 46 L-48 58 C-60 70 -78 62 -76 46Z" fill="${b}"/>
  <rect x="-52" y="10" width="22" height="7" rx="2" fill="${d}" opacity=".55"/><rect x="-44.5" y="2.5" width="7" height="22" rx="2" fill="${d}" opacity=".55"/>
  <circle cx="38" cy="6" r="5" fill="${d}" opacity=".55"/><circle cx="50" cy="18" r="5" fill="${d}" opacity=".55"/><circle cx="26" cy="18" r="5" fill="${d}" opacity=".55"/><circle cx="38" cy="30" r="5" fill="${d}" opacity=".55"/>
  <circle cx="-14" cy="32" r="8" fill="${d}" opacity=".4"/><circle cx="14" cy="32" r="8" fill="${d}" opacity=".4"/></g>`,
remote:(b,d,l)=>`<g transform="translate(100 108)">
  <rect x="-58" y="-50" width="88" height="62" rx="6" fill="${b}"/>
  <rect x="-52" y="-44" width="76" height="50" rx="3" fill="${d}" opacity=".5"/>
  <path d="M-20 -30 L2 -19 L-20 -8Z" fill="${l}"/>
  <rect x="-22" y="12" width="16" height="10" fill="${b}"/><rect x="-36" y="20" width="44" height="7" rx="3" fill="${b}"/>
  <path d="M38 -56 a34 34 0 0 1 34 34" fill="none" stroke="${l}" stroke-width="7" stroke-linecap="round"/>
  <path d="M38 -40 a18 18 0 0 1 18 18" fill="none" stroke="${l}" stroke-width="7" stroke-linecap="round"/>
  <circle cx="40" cy="-22" r="5" fill="${l}"/>
  <path d="M-10 40 C-10 32 -2 28 6 28 L44 28 C52 28 60 32 60 40 L62 54 C63 62 54 66 48 60 L42 54 L8 54 L2 60 C-4 66 -13 62 -12 54Z" fill="${b}"/>
  <circle cx="44" cy="40" r="3.5" fill="${d}" opacity=".55"/><rect x="2" y="38" width="14" height="5" rx="2" fill="${d}" opacity=".55"/></g>`,
ps5:(b,d,l)=>`<g transform="translate(100 102)">
  <rect x="-15" y="-66" width="30" height="132" rx="6" fill="${d}"/>
  <path d="M-15 -60 C-34 -64 -46 -76 -50 -78 C-48 -40 -44 20 -40 64 L-15 70Z" fill="${b}"/>
  <path d="M15 -60 C34 -64 46 -76 50 -78 C48 -40 44 20 40 64 L15 70Z" fill="${b}"/>
  <path d="M-15 -60 C-34 -64 -46 -76 -50 -78 C-49 -60 -48 -40 -47 -20 L-15 -30Z" fill="${l}" opacity=".7"/>
  <rect x="-3" y="-56" width="6" height="112" rx="3" fill="#3d9bff" opacity=".85"/>
  <rect x="-34" y="66" width="68" height="8" rx="4" fill="${d}" opacity=".5"/></g>`,
psx:(b,d,l)=>`<g transform="translate(100 108)">
  <rect x="-72" y="-42" width="144" height="84" rx="8" fill="${b}"/>
  <circle cx="-8" cy="-6" r="31" fill="${l}"/><circle cx="-8" cy="-6" r="31" fill="none" stroke="${d}" stroke-width="3" opacity=".35"/>
  <circle cx="-8" cy="-6" r="6" fill="${d}" opacity=".5"/>
  <rect x="36" y="-30" width="26" height="8" rx="3" fill="${d}" opacity=".4"/><rect x="36" y="-16" width="26" height="8" rx="3" fill="${d}" opacity=".4"/>
  <rect x="-64" y="24" width="40" height="10" rx="3" fill="${d}" opacity=".35"/><rect x="22" y="24" width="40" height="10" rx="3" fill="${d}" opacity=".35"/></g>`,
psp:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-84" y="-34" width="168" height="68" rx="34" fill="${b}"/>
  <rect x="-46" y="-26" width="92" height="52" rx="3" fill="${d}"/><rect x="-42" y="-22" width="84" height="44" rx="2" fill="${l}" opacity=".35"/>
  ${dpad(-66,0,12,d)}${dots([[66,-9],[75,0],[66,9],[57,0]],3.6,d,.6)}</g>`,
psvita:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-86" y="-36" width="172" height="72" rx="36" fill="${b}"/>
  <rect x="-50" y="-30" width="100" height="60" rx="4" fill="${d}"/><rect x="-46" y="-26" width="92" height="52" rx="3" fill="${l}" opacity=".3"/>
  ${dpad(-68,-6,11,d)}${dots([[68,-14],[77,-6],[68,2],[59,-6]],3.4,d,.6)}
  <circle cx="-66" cy="18" r="6" fill="${d}" opacity=".5"/><circle cx="66" cy="18" r="6" fill="${d}" opacity=".5"/></g>`,
nes:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-74" y="-40" width="148" height="80" rx="4" fill="${b}"/>
  <rect x="-74" y="-40" width="148" height="34" rx="4" fill="${l}"/>
  <rect x="-60" y="-30" width="120" height="16" rx="2" fill="${d}" opacity=".25"/>
  <rect x="-74" y="6" width="148" height="34" fill="${d}" opacity=".7"/>
  <rect x="-62" y="18" width="14" height="10" fill="${b}"/><rect x="-42" y="18" width="14" height="10" fill="${b}"/>
  <rect x="34" y="20" width="26" height="6" fill="#e0564d"/></g>`,
snes:(b,d,l)=>`<g transform="translate(100 106)">
  <path d="M-76 -26 Q-76 -40 -62 -40 L62 -40 Q76 -40 76 -26 L76 30 Q76 40 64 40 L-64 40 Q-76 40 -76 30Z" fill="${b}"/>
  <rect x="-40" y="-40" width="80" height="26" rx="4" fill="${d}" opacity=".55"/>
  <rect x="-60" y="2" width="22" height="10" rx="3" fill="${d}" opacity=".4"/><rect x="38" y="2" width="22" height="10" rx="3" fill="${d}" opacity=".4"/>
  ${dots([[-18,22],[-6,22]],4,"#8b7fd8")}${dots([[6,22],[18,22]],4,"#a99ee6")}</g>`,
n64:(b,d,l)=>`<g transform="translate(100 108)">
  <path d="M-80 -6 Q-80 -34 -50 -34 L50 -34 Q80 -34 80 -6 L80 30 Q80 40 70 40 L-70 40 Q-80 40 -80 30Z" fill="${b}"/>
  <rect x="-34" y="-46" width="68" height="18" rx="3" fill="${d}" opacity=".7"/>
  ${[0,1,2,3].map(i=>`<rect x="${-58+i*32}" y="22" width="20" height="10" rx="2" fill="${d}" opacity=".45"/>`).join('')}
  <circle cx="-50" cy="-8" r="5" fill="#ffd24a"/><circle cx="50" cy="-8" r="5" fill="#e0564d"/></g>`,
gc:(b,d,l)=>`<g transform="translate(100 104)">
  <path d="M-50 -30 L0 -56 L50 -30 L0 -4Z" fill="${l}"/>
  <path d="M-50 -30 L0 -4 L0 60 L-50 34Z" fill="${b}"/>
  <path d="M50 -30 L0 -4 L0 60 L50 34Z" fill="${d}" opacity=".85"/>
  <ellipse cx="0" cy="-30" rx="18" ry="10" fill="${b}"/><ellipse cx="0" cy="-30" rx="6" ry="3.4" fill="${d}" opacity=".7"/>
  <path d="M-40 6 L-26 13 L-26 24 L-40 17Z" fill="${d}" opacity=".35"/></g>`,
wii:(b,d,l)=>`<g transform="translate(92 102)">
  <rect x="-18" y="-66" width="36" height="128" rx="7" fill="${b}"/>
  <rect x="-18" y="-66" width="10" height="128" rx="5" fill="${l}"/>
  <rect x="-3" y="-54" width="6" height="66" rx="3" fill="#5ec8ff"/>
  <rect x="-26" y="58" width="52" height="10" rx="4" fill="${d}" opacity=".4"/>
  <g transform="translate(46 8) rotate(12)"><rect x="-10" y="-46" width="20" height="92" rx="9" fill="${b}"/>${dots([[0,-30]],4.5,d,.5)}<circle cy="-8" r="6" fill="${d}" opacity=".35"/></g></g>`,
wiiu:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-86" y="-44" width="172" height="88" rx="22" fill="${b}"/>
  <rect x="-48" y="-34" width="96" height="62" rx="3" fill="${d}"/><rect x="-44" y="-30" width="88" height="54" rx="2" fill="${l}" opacity=".3"/>
  <circle cx="-68" cy="-14" r="9" fill="${d}" opacity=".45"/><circle cx="68" cy="-14" r="9" fill="${d}" opacity=".45"/>
  ${dpad(-66,14,9,d,.55)}${dots([[66,8],[73,15],[66,22],[59,15]],3,d,.55)}</g>`,
switch:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-82" y="-44" width="28" height="88" rx="14" fill="#2fc4e8"/><rect x="54" y="-44" width="28" height="88" rx="14" fill="#ff5c5c"/>
  <rect x="-56" y="-44" width="112" height="88" rx="6" fill="${d}"/><rect x="-48" y="-36" width="96" height="72" rx="3" fill="${l}" opacity=".92"/>
  <circle cx="-68" cy="-18" r="6" fill="${d}" opacity=".6"/><circle cx="68" cy="14" r="6" fill="${d}" opacity=".6"/></g>`,
gb:(b,d,l)=>`<g transform="translate(100 102)">
  <path d="M-48 -72 L48 -72 L48 60 Q48 72 26 74 L-48 74Z" fill="${b}"/>
  <rect x="-38" y="-62" width="76" height="62" rx="6" fill="${d}" opacity=".55"/><rect x="-26" y="-52" width="52" height="42" fill="#9bbc5c"/>
  ${dpad(-22,26,12,d)}${dots([[18,30],[32,22]],6,"#a3366b")}
  <rect x="-16" y="54" width="10" height="4" rx="2" fill="${d}" opacity=".5" transform="rotate(-25 -11 56)"/><rect x="2" y="54" width="10" height="4" rx="2" fill="${d}" opacity=".5" transform="rotate(-25 7 56)"/></g>`,
gbc:(b,d,l)=>`<g transform="translate(100 102)">
  <path d="M-44 -70 L44 -70 L44 50 Q44 72 0 74 Q-44 72 -44 50Z" fill="${b}"/>
  <rect x="-36" y="-60" width="72" height="58" rx="6" fill="${d}" opacity=".7"/><rect x="-24" y="-50" width="48" height="38" fill="${l}" opacity=".5"/>
  ${dpad(-20,24,11,d)}${dots([[16,28],[30,20]],6,d,.6)}</g>`,
gba:(b,d,l)=>`<g transform="translate(100 104)">
  <path d="M-86 -24 Q-86 -40 -66 -40 L66 -40 Q86 -40 86 -24 L86 22 Q86 40 60 40 L-60 40 Q-86 40 -86 22Z" fill="${b}"/>
  <rect x="-42" y="-32" width="84" height="58" rx="5" fill="${d}" opacity=".75"/><rect x="-32" y="-24" width="64" height="42" fill="${l}" opacity=".45"/>
  ${dpad(-64,0,11,d)}${dots([[60,4],[72,-6]],6,d,.6)}</g>`,
nds:(b,d,l)=>`<g transform="translate(100 100)">
  <rect x="-58" y="-72" width="116" height="70" rx="8" fill="${b}"/><rect x="-40" y="-62" width="80" height="52" rx="3" fill="${d}"/><rect x="-36" y="-58" width="72" height="44" rx="2" fill="${l}" opacity=".35"/>
  <rect x="-58" y="2" width="116" height="72" rx="8" fill="${b}"/><rect x="-30" y="12" width="60" height="46" rx="3" fill="${d}"/><rect x="-27" y="15" width="54" height="40" rx="2" fill="${l}" opacity=".25"/>
  ${dpad(-44,34,10,d)}${dots([[44,26],[51,33],[44,40],[37,33]],3.3,d,.6)}</g>`,
"3ds":(b,d,l)=>`<g transform="translate(100 100)">
  <rect x="-62" y="-72" width="124" height="70" rx="8" fill="${b}"/><rect x="-48" y="-62" width="96" height="52" rx="3" fill="${d}"/><rect x="-44" y="-58" width="88" height="44" rx="2" fill="${l}" opacity=".35"/>
  <rect x="-62" y="2" width="124" height="72" rx="8" fill="${b}"/><rect x="-30" y="12" width="60" height="46" rx="3" fill="${d}"/><rect x="-27" y="15" width="54" height="40" rx="2" fill="${l}" opacity=".25"/>
  <circle cx="-46" cy="22" r="7" fill="${d}" opacity=".5"/>${dpad(-46,46,8,d,.55)}${dots([[46,26],[53,33],[46,40],[39,33]],3.3,d,.6)}</g>`,
xbox:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-78" y="-40" width="156" height="80" rx="10" fill="${b}"/>
  <rect x="-78" y="-40" width="156" height="14" rx="7" fill="${l}"/>
  <circle cx="0" cy="-4" r="22" fill="${d}" opacity=".7"/><circle cx="0" cy="-4" r="13" fill="#7fe05a" opacity=".85"/>
  <rect x="-66" y="22" width="40" height="8" rx="3" fill="${d}" opacity=".4"/><rect x="26" y="22" width="40" height="8" rx="3" fill="${d}" opacity=".4"/></g>`,
xbox360:(b,d,l)=>`<g transform="translate(100 102)">
  <path d="M-26 -70 Q-34 0 -26 70 L26 70 Q34 0 26 -70Z" fill="${b}"/>
  <path d="M-26 -70 Q-30 0 -26 70 L-16 70 Q-20 0 -16 -70Z" fill="${l}"/>
  <rect x="-14" y="-56" width="28" height="44" rx="3" fill="${d}" opacity=".2"/>
  <circle cx="0" cy="24" r="8" fill="${d}" opacity=".3"/><circle cx="0" cy="24" r="5" fill="#8ee05a"/></g>`,
genesis:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-80" y="-36" width="160" height="72" rx="10" fill="${b}"/>
  <circle cx="-12" cy="-6" r="26" fill="${d}" opacity=".85"/><circle cx="-12" cy="-6" r="18" fill="${d}"/>
  <rect x="-40" y="-36" width="56" height="12" rx="3" fill="${d}" opacity=".6"/>
  <rect x="30" y="-10" width="38" height="6" rx="2" fill="#e0564d"/><rect x="30" y="2" width="38" height="4" rx="2" fill="${d}" opacity=".4"/></g>`,
sms:(b,d,l)=>`<g transform="translate(100 106)">
  <path d="M-80 -20 L-60 -38 L80 -38 L80 34 L-80 34Z" fill="${b}"/>
  <path d="M-80 -20 L-60 -38 L80 -38 L80 -20Z" fill="${d}" opacity=".7"/>
  <rect x="-60" y="-6" width="70" height="6" rx="2" fill="#e0564d"/><rect x="24" y="10" width="44" height="12" rx="2" fill="${d}" opacity=".4"/></g>`,
gg:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-88" y="-38" width="176" height="76" rx="30" fill="${b}"/>
  <rect x="-42" y="-30" width="84" height="60" rx="5" fill="${d}"/><rect x="-32" y="-22" width="64" height="44" fill="${l}" opacity=".45"/>
  ${dpad(-66,0,12,d)}${dots([[60,6],[74,-4]],6.5,d,.6)}</g>`,
segacd:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-80" y="-42" width="160" height="84" rx="8" fill="${b}"/>
  <rect x="-80" y="-42" width="160" height="38" rx="8" fill="${d}" opacity=".75"/>
  <circle cx="0" cy="-23" r="14" fill="${l}" opacity=".9"/><circle cx="0" cy="-23" r="4" fill="${d}"/>
  <rect x="-60" y="12" width="120" height="6" rx="2" fill="${d}" opacity=".45"/><rect x="40" y="26" width="24" height="5" rx="2" fill="#e0564d"/></g>`,
"32x":(b,d,l)=>`<g transform="translate(100 108)">
  <rect x="-80" y="0" width="160" height="40" rx="10" fill="${b}"/>
  <path d="M-36 -52 L36 -52 L46 0 L-46 0Z" fill="${d}" opacity=".85"/>
  <path d="M-30 -46 L30 -46 L34 -30 L-34 -30Z" fill="${l}" opacity=".35"/>
  <rect x="-20" y="-20" width="40" height="5" rx="2" fill="#ffd24a"/></g>`,
saturn:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-80" y="-38" width="160" height="76" rx="12" fill="${b}"/>
  <circle cx="-14" cy="-4" r="30" fill="${l}"/><circle cx="-14" cy="-4" r="30" fill="none" stroke="${d}" stroke-width="3" opacity=".35"/>
  <ellipse cx="-14" cy="-4" rx="44" ry="10" fill="none" stroke="${d}" stroke-width="2.5" opacity=".35" transform="rotate(-18 -14 -4)"/>
  <rect x="36" y="-24" width="30" height="8" rx="3" fill="${d}" opacity=".4"/><rect x="36" y="-10" width="30" height="8" rx="3" fill="${d}" opacity=".4"/></g>`,
dreamcast:(b,d,l)=>`<g transform="translate(100 108)">
  <path d="M-62 -42 L62 -42 Q72 -42 72 -32 L72 34 Q72 42 62 42 L-62 42 Q-72 42 -72 34 L-72 -32 Q-72 -42 -62 -42Z" fill="${b}"/>
  <circle cx="0" cy="-6" r="32" fill="${l}"/><circle cx="0" cy="-6" r="32" fill="none" stroke="${d}" stroke-width="2.5" opacity=".25"/>
  <path d="M10 -20 a12 12 0 1 0 6 16" stroke="#f08a3a" stroke-width="5" fill="none" stroke-linecap="round"/>
  ${[0,1,2,3].map(i=>`<rect x="${-58+i*31}" y="30" width="22" height="7" rx="2" fill="${d}" opacity=".4"/>`).join('')}</g>`,
arcade:(b,d,l)=>`<g transform="translate(100 102)">
  <path d="M-44 -74 L44 -74 L44 -44 L54 -30 L54 74 L-54 74 L-54 -30 L-44 -44Z" fill="${b}"/>
  <rect x="-40" y="-70" width="80" height="20" rx="3" fill="#ffd24a"/>
  <rect x="-38" y="-40" width="76" height="56" rx="4" fill="${d}"/><rect x="-32" y="-34" width="64" height="44" rx="2" fill="${l}" opacity=".3"/>
  <rect x="-54" y="22" width="108" height="20" fill="${d}" opacity=".25"/>
  <circle cx="-24" cy="30" r="5" fill="#e0564d"/>${dots([[10,32],[22,32],[34,32]],4,d,.6)}</g>`,
pce:(b,d,l)=>`<g transform="translate(100 106)">
  <rect x="-66" y="-48" width="132" height="96" rx="8" fill="${b}"/>
  <rect x="-66" y="-48" width="132" height="34" rx="8" fill="${d}" opacity=".7"/>
  <rect x="-40" y="-38" width="80" height="14" rx="2" fill="${l}" opacity=".5"/>
  <rect x="-50" y="10" width="40" height="6" rx="2" fill="#e0564d"/><rect x="16" y="8" width="34" height="22" rx="3" fill="${d}" opacity=".3"/></g>`,
atari2600:(b,d,l)=>`<g transform="translate(100 108)">
  <path d="M-80 -10 L-66 -34 L66 -34 L80 -10 L80 34 L-80 34Z" fill="${d}"/>
  <path d="M-66 -34 L66 -34 L76 -16 L-76 -16Z" fill="#c78a4c"/>
  ${[0,1,2,3,4,5].map(i=>`<rect x="${-62+i*24}" y="-6" width="10" height="16" rx="2" fill="${b}" opacity=".85"/>`).join('')}
  <rect x="-80" y="22" width="160" height="12" fill="#c78a4c" opacity=".8"/></g>`,
lynx:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-90" y="-36" width="180" height="72" rx="20" fill="${b}"/>
  <rect x="-40" y="-28" width="80" height="56" rx="4" fill="${d}"/><rect x="-34" y="-22" width="68" height="44" rx="2" fill="${l}" opacity=".35"/>
  ${dpad(-66,0,12,d)}${dots([[66,-8],[66,10]],7,d,.6)}</g>`,
ngp:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-84" y="-34" width="168" height="68" rx="30" fill="${b}"/>
  <rect x="-36" y="-28" width="72" height="56" rx="4" fill="${d}"/><rect x="-28" y="-20" width="56" height="40" rx="2" fill="${l}" opacity=".35"/>
  <circle cx="-62" cy="0" r="13" fill="${d}" opacity=".55"/><circle cx="-62" cy="0" r="6" fill="${d}"/>${dots([[60,6],[72,-6]],6,d,.6)}</g>`,
ws:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-80" y="-38" width="160" height="76" rx="14" fill="${b}"/>
  <rect x="-40" y="-30" width="80" height="60" rx="4" fill="${d}"/><rect x="-34" y="-24" width="68" height="48" rx="2" fill="${l}" opacity=".35"/>
  ${dots([[-62,-12],[-54,-4],[-62,4],[-70,-4]],3.5,d,.6)}${dots([[62,6],[70,-6]],6,d,.6)}</g>`,
ports:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-70" y="-50" width="140" height="100" rx="14" fill="${b}"/>
  <path d="M-30 -18 L0 -34 L30 -18 L30 18 L0 34 L-30 18Z" fill="${d}" opacity=".75"/>
  <path d="M-30 -18 L0 -2 L30 -18" stroke="${l}" stroke-width="3" fill="none"/><path d="M0 -2 L0 34" stroke="${l}" stroke-width="3"/></g>`,
dos:(b,d,l)=>`<g transform="translate(100 98)">
  <rect x="-70" y="-56" width="140" height="96" rx="8" fill="${b}"/>
  <rect x="-58" y="-46" width="116" height="74" rx="4" fill="${d}"/>
  <text x="-48" y="-18" font-family="monospace" font-size="18" fill="#7cf09a">C:\\&gt;_</text>
  <rect x="-40" y="40" width="80" height="10" fill="${b}"/><rect x="-60" y="50" width="120" height="10" rx="4" fill="${b}"/></g>`,
android:(b,d,l)=>`<g transform="translate(100 104)">
  <rect x="-40" y="-74" width="80" height="148" rx="14" fill="${d}"/>
  <rect x="-34" y="-62" width="68" height="120" rx="4" fill="${l}" opacity=".9"/>
  ${[0,1,2].map(r=>[0,1,2].map(c=>`<rect x="${-26+c*20}" y="${-50+r*22}" width="13" height="13" rx="4" fill="#5bb974" opacity="${.5+((r+c)%3)*.2}"/>`).join('')).join('')}
  <rect x="-12" y="64" width="24" height="4" rx="2" fill="${l}" opacity=".6"/></g>`,
};
const SYS={nes:'#c94f4f',snes:'#7b6fd6',n64:'#3fa06b',gc:'#6c5ce7',wii:'#6e9ec8',wiiu:'#3ba0c8',gb:'#7f9a55',gbc:'#5bc0a8',gba:'#7e6be0',nds:'#8f98ab','3ds':'#4fb3d9',switch:'#e8434f',
psx:'#7d8aa3',ps2:'#3554d6',ps3:'#2f3f80',psp:'#5a6886',psvita:'#3f86c0',xbox:'#4f9a3c',xbox360:'#6aaa3a',genesis:'#3d4fc9',sms:'#3e7ed0',gg:'#4fa08f',segacd:'#4d5db0',
'32x':'#b25a5a',saturn:'#6f7594',dreamcast:'#e07330',arcade:'#d9a32a',pce:'#c95a9b',atari2600:'#b5753a',lynx:'#a5784a',ngp:'#4f80ad',ws:'#79a84a',ps4:'#24418f',ps5:'#3b4a6b',windows:'#2d7dd2',remote:'#4b3fa0',steam:'#2a475e',ports:'#d8941f',dos:'#627387',android:'#3fa45a'};
function shade(hex,f){const n=parseInt(hex.slice(1),16);let r=n>>16,g=n>>8&255,b=n&255;const t=f<0?0:255,p=Math.abs(f);r=Math.round((t-r)*p+r);g=Math.round((t-g)*p+g);b=Math.round((t-b)*p+b);return '#'+((1<<24)|(r<<16)|(g<<8)|b).toString(16).slice(1)}
function tile(k,size=512,wide=false){
 const c1=shade(SYS[k],0.08), c2=shade(SYS[k],-0.45);
 const W=wide?356:200, ox=wide?W-200-20:0;
 return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${W} 200" width="${wide?size*W/200:size}" height="${size}"><defs><linearGradient id="g${k}" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${c1}"/><stop offset="1" stop-color="${c2}"/></linearGradient>
 <filter id="s${k}" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy="9" stdDeviation="7" flood-color="#000" flood-opacity=".42"/></filter></defs>
 <rect width="${W}" height="200" fill="url(#g${k})"/><circle cx="${W-40}" cy="30" r="80" fill="#fff" opacity=".07"/><circle cx="20" cy="190" r="62" fill="#000" opacity=".12"/>
 <g transform="translate(${ox} 0)" filter="url(#s${k})">${A[k]('#f4f6fb','#20242f','#ffffff')}</g></svg>`}
if(typeof module!=='undefined')module.exports={A,SYS,tile};
