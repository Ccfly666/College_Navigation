function originalCampusArt(){
const tree=(x,y,s)=>`<g transform="translate(${x} ${y}) scale(${s})"><path fill="#42b9ae" d="M0 0C-31-2-15-59 0-70C14-61 29-4 0 0"/><path fill="#1d8da0" d="M0-70Q8-20-9-3C30 12 15-59 0-70"/><path d="M0 12V-44M0-12l-9-13M0-24l7-10" fill="none" stroke="#244b96" stroke-width="2"/></g>`;
const block=(x,y,n,m,color)=>`<g transform="translate(${x} ${y})"><path fill="${color}" d="M0 0h${n*14+6}v${m*18+16}H0z"/><path fill="#526cbd" d="M-4 0l9-13h${n*14-4}l9 13z"/><path stroke="#ffcd85" stroke-width="4" d="M-3 0h${n*14+12}"/>${seq(m,j=>seq(n,i=>`<path fill="#6488cf" d="M${7+14*i} ${7+18*j}h6v11h-6z"/>`))}</g>`;
return svg('0 0 500 320',`
<defs><linearGradient id="sky" x2="0" y2="1"><stop stop-color="#70b7ff" stop-opacity="0"/><stop offset=".57" stop-color="#94d8ff"/><stop offset="1" stop-color="#fff3d1"/></linearGradient><linearGradient id="field" x2="0" y2=".9"><stop stop-color="#3e83df"/><stop offset="1" stop-color="#183582"/></linearGradient></defs>
<path fill="url(#sky)" d="M0 0h500v320H0z"/><circle cx="364" cy="132" r="76" fill="#fff" opacity=".13"/><circle cx="364" cy="132" r="61" fill="#ffde83"/>
<path fill="#e6f7ff" d="M-5 92Q8 78 36 79Q55 45 86 73Q104 71 111 84Q150 82 168 92M378 96Q389 85 411 85Q416 66 437 70Q454 32 491 62L520 50V96M192 126q19-11 32-9q19-30 44-3q22-3 41 12"/>
<path fill="#9ac6f4" d="M0 154Q32 98 108 136T260 150Q302 146 369 157Q448 98 515 133V245H0"/><path fill="#83abe9" d="M0 160Q80 125 164 178Q229 145 316 192Q417 155 500 141V266H0"/>
<g fill="#608cdd">${seq(29,i=>`<rect x="${i*18}" y="${158+19*Math.cos(i*2)}" width="16" height="80"/>`)}</g>
${block(19,181,5,4,'#dae8fc')}${block(200,169,8,4,'#fff6e3')}${block(354,169,8,4,'#fff0d1')}
<path fill="#5272b9" d="M300 166v-55l19-23 22 23v56"/><path stroke="#fff8de" stroke-width="4" d="M319 103V67"/><path fill="#ff7759" d="M321 68l27 6-27 8"/><path fill="#fff3d4" d="M298 110h44v70h-44z"/><path fill="#ff9166" d="M292 111l27-24 29 24M297 140h46v5h-46z"/><path fill="#f5cb9c" d="M335 112h7v55h-7z"/>
<circle cx="319" cy="126" r="11" fill="white" stroke="#5674ba" stroke-width="3"/><path d="M319 119v7l6 2" fill="none" stroke="#32578b" stroke-width="2"/>
<path fill="#ff9369" d="M262 183l57-31 58 31"/><path fill="#fff4de" d="M268 186l51-26 51 26z"/><path fill="#5975b9" d="M275 186h87v50h-87z"/>
${seq(6,i=>`<path fill="#fff6d8" d="M${276+i*16} 186h8v50h-8z"/>`)}
<path stroke="#fff8dc" stroke-width="7" d="M268 184h102M271 234h96"/><path stroke="#e0c7ae" stroke-width="5" d="M267 239h104"/>
${seq(8,i=>tree(168+i*13,234,.85+(i%4)*.15))}${seq(9,i=>tree(385+i*15,234,.66+(i%4)*.28))}
<path fill="#56bbaa" d="M0 217q182 6 306 26q78-3 194-26v108H0z"/><path fill="#fff2cc" d="M294 242h49q-89 14-11 25t64 55H193q168-32 91-45t10-35"/>
<path fill="url(#field)" d="M0 172q29-24 52 27q30-8 49 36q75 3 164 85H0M500 160q-24 0-31 45q-37-6-52 47q-59 10-95 68h178"/><path fill="#192e74" d="M0 250q64 5 100 70H0M500 234q-12-8-32 30q-36-2-73 56h105"/>
${seq(13,i=>`<path d="M${400+i*9} 323q-17 -26 -13 -${20+i*3}q16 2 18 ${20+i*3}" fill="${['#35a9b5','#366ad4','#178796'][i%3]}"/>`)}
<g transform="translate(91 111) rotate(-4 65 140)">
<path fill="#f49b69" d="M56 94l2-31 36 5-5 31z"/><path fill="#ffbf8e" d="M47 45Q56 14 96 31Q112 33 110 60l4 7-5 2q-2 21-27 16z"/><path fill="#172e67" d="M53 89Q40 78 46 67Q28 60 38 43Q27 25 49 23Q51 7 64 12Q75-5 94 9Q113 5 116 21l13 1q-4 9-13 10q5 11-9 16q-10 0-12 15q-12-11-12 4L70 83z"/><path fill="#2b4b95" d="M40 43Q48 15 73 18Q82 6 99 15L88 22Q62 22 56 34Q51 31 40 43"/>
<path fill="#fff3d7" d="M47 89l8-11 36 4 9 13 27 13-12 106H27z"/><path fill="#ffb52d" d="M-11 214L0 141Q3 109 47 95l46-6 37 20q11 3 16 31l14 74z"/><path fill="#ff8729" d="M5 208l23-66 22 73M88 117l28 6q9 45 18 91H89"/><path fill="#ffca44" d="M39 88q32-6 55-2l27 20-19 18-69-9-19-13z"/>
<path stroke="#1c397c" stroke-width="11" fill="none" d="M32 146q4-40 24-44m24-1q28 3 36 109"/><path fill="#173873" d="M6 216L12 154Q17 115 61 116Q102 115 104 164l4 54z"/><path fill="#3364ba" d="M6 216L13 151Q18 115 60 116Q88 124 86 165L84 216z"/><path fill="#1d4288" d="M16 216v-32q1-17 25-17h20q17 0 16 22v27"/><path stroke="#669aec" fill="none" stroke-width="3" d="M16 160q4-38 44-40M24 180h42"/><path fill="#ffdc74" d="M46 133l10 9-10 9-10-9z"/></g>
<path d="M44 25q48 37 128 1t80 5q-3 21-26 9q-22-13 40-25L346 7" stroke="white" stroke-width="2" stroke-dasharray="6 7" fill="none" opacity=".85"/>
<g transform="translate(318 4) rotate(-10)"><path fill="#b9dbff" d="M0 1l86-13-48 47-11-19z"/><path fill="white" d="M0 1l86-13-62 23zM86-12L53 27 32 15z"/><path fill="#5181de" d="M32 15l6 20 4-14z"/></g>
<path d="M236 80q8-3 13 4q6-10 16-9m-61 24q8-3 13 4q6-10 16-9M423 22q6-3 11 3q6-8 13-7" fill="none" stroke="#315b9d" stroke-width="2.5" stroke-linecap="round"/>
`)
}
art.campus=originalCampusArt()
