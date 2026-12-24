//这一长串是定义自制alert
"use strict"; function _typeof(o) { return _typeof = "function" == typeof Symbol && "symbol" == typeof Symbol.iterator ? function (o) { return typeof o } : function (o) { return o && "function" == typeof Symbol && o.constructor === Symbol && o !== Symbol.prototype ? "symbol" : typeof o }, _typeof(o) } !function (o, t) { "object" === ("undefined" == typeof exports ? "undefined" : _typeof(exports)) && "undefined" != typeof module ? module.exports = t() : "function" == typeof define && define.amd ? define(t) : (o = o || self, o.cocoMessage = t()) }(void 0, function () { function o(o, t) { var e = document.createElement("div"); for (var n in o) { var s = o[n]; "className" == n ? (n = "class", e.setAttribute(n, s)) : "_" == n[0] && e.addEventListener(n.slice(1), s) } if ("string" == typeof t) e.innerHTML = t; else if ("object" == _typeof(t) && t.tagName) e.appendChild(t); else if (t) for (var i = 0; i < t.length; i++) { var r = t[i]; e.appendChild(r) } return e } function t(o, t) { for (var e in t) o.style[e] = t[e]; "" === o.getAttribute("style") && o.removeAttribute("style") } function e(o, t) { var e = o.className || ""; if (!n(e, t)) { var s = e.split(/\s+/); s.push(t), o.className = s.join(" ") } } function n(o, t) { return o.indexOf(t) > -1 } function s(o, t) { var e = o.className || ""; if (n(e, t)) { var s = e.split(/\s+/), i = s.indexOf(t); s.splice(i, 1), o.className = s.join(" ") } "" === o.className && o.removeAttribute("class") } function i() { return r(arguments, "info") } function r(o, t) { var e = {}; for (var n in h) e[n] = h[n]; for (var s = 0; s < o.length; s++) { var i = o[s]; void 0 !== i && ("string" == typeof i || "object" == _typeof(i) ? e.msg = i : "boolean" == typeof i ? e.showClose = i : "function" == typeof i ? e.onClose = i : "number" == typeof i && (e.duration = i)) } return e.type = t, a(e) } function a(e) { var n = e.type, i = e.duration, r = e.msg, a = e.showClose, d = e.onClose, g = 0 === i, p = l(); "loading" == n && (r = "" === r ? "正在加载" : r, g = a, i = 0); var h = o({ className: "coco-msg-wrapper" }, [o({ className: "coco-msg coco-msg-fade-in ".concat(n) }, [o({ className: "coco-msg-icon" }, p[n]), o({ className: "coco-msg-content" }, r), o({ className: "coco-msg-wait ".concat(g ? "coco-msg-pointer" : "coco-msg-wait-hidden"), _click: function () { f(h, d) } }, c(g) || "")])]); return 0 !== i && setTimeout(function () { f(h, d) }, i), m.children.length || document.body.appendChild(m), m.appendChild(h), t(h, { height: h.offsetHeight + "px" }), setTimeout(function () { s(h.children[0], "coco-msg-fade-in") }, 300), function () { f(h, d) } } function c(o) { return o ? '<svg class="coco-msg-close" viewBox="0 0 1024 1024" version="1.1" xmlns="http://www.w3.org/2000/svg" p-id="5514"><path d="M810 274l-238 238 238 238-60 60-238-238-238 238-60-60 238-238-238-238 60-60 238 238 238-238z" p-id="5515"></path></svg>' : "" } function f(o, n) { o && (t(o, { padding: 0, height: 0 }), e(o.children[0], "coco-msg-fade-out"), n && n(), setTimeout(function () { if (o) { for (var t = !1, e = 0; e < m.children.length; e++)m.children[e] === o && (t = !0); t && d(o), o = null, m.children.length || t && d(m) } }, 300)) } function l() { return { info: '\n    <svg  viewBox="0 0 1024 1024" version="1.1" xmlns="http://www.w3.org/2000/svg" p-id="3250"><path d="M469.333333 341.333333h85.333334v469.333334H469.333333z" fill="#ffffff" p-id="3251"></path><path d="M469.333333 213.333333h85.333334v85.333334H469.333333z" fill="#ffffff" p-id="3252"></path><path d="M384 341.333333h170.666667v85.333334H384z" fill="#ffffff" p-id="3253"></path><path d="M384 725.333333h256v85.333334H384z" fill="#ffffff" p-id="3254"></path></svg>\n    ', success: '\n    <svg  viewBox="0 0 1024 1024" version="1.1" xmlns="http://www.w3.org/2000/svg" p-id="1807"><path d="M455.42 731.04c-8.85 0-17.75-3.05-24.99-9.27L235.14 553.91c-16.06-13.81-17.89-38.03-4.09-54.09 13.81-16.06 38.03-17.89 54.09-4.09l195.29 167.86c16.06 13.81 17.89 38.03 4.09 54.09-7.58 8.83-18.31 13.36-29.1 13.36z" p-id="1808" fill="#ffffff"></path><path d="M469.89 731.04c-8.51 0-17.07-2.82-24.18-8.6-16.43-13.37-18.92-37.53-5.55-53.96L734.1 307.11c13.37-16.44 37.53-18.92 53.96-5.55 16.43 13.37 18.92 37.53 5.55 53.96L499.67 716.89c-7.58 9.31-18.64 14.15-29.78 14.15z" p-id="1809" fill="#ffffff"></path></svg>\n    ', warning: '\n    <svg viewBox="0 0 1024 1024" version="1.1" xmlns="http://www.w3.org/2000/svg" p-id="18912"><path d="M468.114286 621.714286c7.314286 21.942857 21.942857 36.571429 43.885714 36.571428s36.571429-14.628571 43.885714-36.571428L585.142857 219.428571c0-43.885714-36.571429-73.142857-73.142857-73.142857-43.885714 0-73.142857 36.571429-73.142857 80.457143l29.257143 394.971429zM512 731.428571c-43.885714 0-73.142857 29.257143-73.142857 73.142858s29.257143 73.142857 73.142857 73.142857 73.142857-29.257143 73.142857-73.142857-29.257143-73.142857-73.142857-73.142858z" p-id="18913" fill="#ffffff"></path></svg>\n    ', error: '\n    <svg viewBox="0 0 1024 1024" version="1.1" xmlns="http://www.w3.org/2000/svg" p-id="5514"><path d="M810 274l-238 238 238 238-60 60-238-238-238 238-60-60 238-238-238-238 60-60 238 238 238-238z" p-id="5515" fill="#ffffff"></path></svg>\n    ', loading: '\n    <div class="coco-msg_loading">\n    <svg class="coco-msg-circular" viewBox="25 25 50 50">\n      <circle class="coco-msg-path" cx="50" cy="50" r="20" fill="none" stroke-width="4" stroke-miterlimit="10"/>\n    </svg>\n    </div>\n    ' } } function d(o) { o && o.parentNode.removeChild(o) } function g() { for (var o = 0; o < m.children.length; o++) { var t = m.children[o]; f(t) } } function p() { var o = document; if (o && o.head) { var t = o.head, e = o.createElement("style"), n = ".coco-msg-stage *{box-sizing:border-box}.coco-msg-stage{position:fixed;top:20px;left:50%;width:auto;transform:translate(-50%,0);z-index:3000;padding-top:constant(safe-area-inset-top);padding-top:env(safe-area-inset-top)}.coco-msg-wrapper{position:relative;left:50%;transform:translate(-50%,0);transition:height .35s ease-out,padding .35s ease-out;padding:8px 0}.coco-msg{padding:10px 16px;border-radius:7px;position:relative;left:50%;transform:translate(-50%,0);display:inline-flex;align-items:center;box-shadow:0 4px 16px rgba(15,15,15,.15);color:rgba(44,44,44,.9);background-color:rgba(255,255,255,1);}.dark .coco-msg{color:rgba(255,255,255,.9);background-color:rgba(36,36,36,.95);box-shadow:0 0 1px 0 rgba(55,55,55,.3)}.coco-msg-icon{position:relative;width:16px;height:16px;border-radius:100px;display:flex;justify-content:center;align-items:center}.coco-msg-icon svg{position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);width:12px;height:12px}.coco-msg-wait{width:20px;height:20px;position:relative;display:inline-flex;justify-content:center;align-items:center;margin-left:10px}.coco-msg-wait:active svg{transform:scale(.7)}.coco-msg-wait svg{transition:.12s ease-out;fill:currentColor}.coco-msg-close{width:14px;height:14px}.coco-msg-content{margin-left:10px;text-align:left;font-size:14px;font-weight:400;word-break:keep-all;line-height:1.57143;display:inline-block}.coco-msg.info .coco-msg-icon{background-color:#3491fa}.coco-msg.success .coco-msg-icon{background-color:#00b42a}.coco-msg.warning .coco-msg-icon{background-color:#f7ba1e}.coco-msg.error .coco-msg-icon{background-color:#f53f3f}.dark .coco-msg.info .coco-msg-icon{background-color:#1d4dd2}.dark .coco-msg.success .coco-msg-icon{background-color:#129a37}.dark .coco-msg.warning .coco-msg-icon{background-color:#cc961f}.dark .coco-msg.error .coco-msg-icon{background-color:#cb2e34}.dark .coco-msg .coco-msg-icon path{fill:rgba(36,36,36,.95)}.coco-msg_loading{flex-shrink:0;width:20px;height:20px;position:relative}.coco-msg-circular{-webkit-animation:coco-msg-rotate 2s linear infinite both;animation:coco-msg-rotate 2s linear infinite both;transform-origin:center center;height:20px!important;width:20px!important;color:#3491fa;margin-top:-1px}.dark .coco-msg-circular{color:#1d4dd2}.coco-msg-path{stroke-dasharray:1,200;stroke-dashoffset:0;stroke:currentColor;-webkit-animation:coco-msg-dash 1.5s ease-in-out infinite;animation:coco-msg-dash 1.5s ease-in-out infinite;stroke-linecap:round}@-webkit-keyframes coco-msg-rotate{100%{transform:translate(-50%,-50%) rotate(360deg)}}@keyframes coco-msg-rotate{100%{transform:translate(-50%,-50%) rotate(360deg)}}@-webkit-keyframes coco-msg-dash{0%{stroke-dasharray:1,200;stroke-dashoffset:0}50%{stroke-dasharray:89,200;stroke-dashoffset:-35px}100%{stroke-dasharray:89,200;stroke-dashoffset:-124px}}@keyframes coco-msg-dash{0%{stroke-dasharray:1,200;stroke-dashoffset:0}50%{stroke-dasharray:89,200;stroke-dashoffset:-35px}100%{stroke-dasharray:89,200;stroke-dashoffset:-124px}}.coco-msg-pointer{cursor:pointer}.coco-msg-wait-hidden{display:none}.coco-msg-fade-in{-webkit-animation:coco-msg-fade .22s ease-out both;animation:coco-msg-fade .22s ease-out both}.coco-msg-fade-out{animation:coco-msg-fade .22s linear reverse both}@-webkit-keyframes coco-msg-fade{0%{opacity:0;transform:translate(-50%,-80%)}to{opacity:1;transform:translate(-50%,0)}}@keyframes coco-msg-fade{0%{opacity:0;transform:translate(-50%,-80%)}to{opacity:1;transform:translate(-50%,0)}}"; e.innerHTML = n, t.appendChild(e) } } if ("undefined" != typeof window) { var m = o({ className: "coco-msg-stage" }), h = { msg: "", duration: 2e3, showClose: !1 }, u = { info: function () { return r(arguments, "info") }, success: function () { return r(arguments, "success") }, warning: function () { return r(arguments, "warning") }, error: function () { return r(arguments, "error") }, loading: function () { return r(arguments, "loading") }, destroyAll: function () { g() }, config: function (o) { for (var t in o) Object.hasOwnProperty.call(o, t) && void 0 !== o[t] && (h[t] = o[t]) } }; for (var v in u) i[v] = u[v]; return p(), i } });
window.onload = function () {
    var clickEvent = new Event('click');//创建点击对象事件

    //升序降序按钮
    //资源专区 切换课程与书籍
    // Sort selection is owned by Vue.majorSort.
    //--------------------------------志愿导航---END-----------------------------------//


    //--------------------------------专业趋势---Start-----------------------------------//
    //热门专业选择区域(热门模块选择样式 信息区域标题更改 信息区域简介更改 星星变更) 
    var hot_major_select = document.getElementById('hot_major_select').getElementsByTagName('li');
    var major_info_name = document.getElementById('major_info_name');
    // var star = document.getElementsByClassName('star')
    // var star_numb = document.getElementById('star_numb');
    var man_rate = document.getElementById('man_aqua');
    var rate_numb = document.getElementsByClassName('rate_numb');
    var text_box = document.getElementById('text_box').getElementsByTagName('p');
    var major_info_names = ["计算机", "医学", "金融", "师范", "法学", "军事"];
    // var recommend_star = [4, 5, 4, 5, 4, 5];
    var sex_rate = [66, 44, 43, 9, 37, 78];
    var hot_major_idx = 0;
    for (var i = 0; i < hot_major_select.length; i++) {
        hot_major_select[i].setAttribute('index', i);
        hot_major_select[i].addEventListener('click', function () {
            if (hot_major_idx != this.getAttribute('index')) {
                text_box[hot_major_idx].style.display = 'none';
                hot_major_select[hot_major_idx].classList.remove('hot_major_focus');//选项变色
                hot_major_idx = this.getAttribute('index');
                hot_major_select[hot_major_idx].classList.add('hot_major_focus');
                major_info_name.textContent = major_info_names[hot_major_idx]; //信息去标题改变
                text_box[hot_major_idx].style.display = 'block'; //信息简介更改
                major_item[0].dispatchEvent(clickEvent); //信息item变为第一个
                // star_numb.textContent = recommend_star[hot_major_idx]; //星星数量改变
                man_rate.style.width = sex_rate[hot_major_idx] + "%";
                rate_numb[0].textContent = sex_rate[hot_major_idx] + ".00%";
                rate_numb[1].textContent = (100 - sex_rate[hot_major_idx]) + ".00%";
                // for (var i = 0; i < star.length; i++) //星星图标增加与消失
                // {
                //     if (i < recommend_star[hot_major_idx])
                //         star[i].src = "../img/wjx1.png";//将每个星星图标设置为空心
                //     else
                //         star[i].src = "../img/wjx0.png";//将每个星星图标设置为空心
                // }
            }
        })
    }

    //信息区域item的更改 变色 下方内容更改
    var major_item = document.getElementById('major_item').getElementsByTagName('li');
    var item_main = document.getElementsByClassName('item_main');
    var major_item_idx = 0;
    var major_item_son = document.getElementById('major_item_son');
    var major_items = ["专业简介", "必备能力", "相关就业", "用户评价"];
    for (var i = 0; i < major_item.length; i++) {
        major_item[i].setAttribute('index', i);
        major_item[i].addEventListener('click', function () {
            major_item[major_item_idx].classList.remove('item_focus');//选项变色
            item_main[major_item_idx].style.display = 'none';//主题信息区域消失
            major_item_idx = this.getAttribute('index');
            major_item[major_item_idx].classList.add('item_focus');
            major_item_son.textContent = major_items[major_item_idx];
            item_main[major_item_idx].style.display = 'block';//主题信息区域显示
        })
    }
    //点击用户评价

    //点击必备技能
    var ability = document.getElementById('ability');
    var ab_name = [
        "逻辑思维能力", "学习能力", "数学能力", "外语能力", "专注力", "分析能力", "创新精神", "实践能力", "团队协作",
        "组织能力", "沟通能力", "人文关怀", "道德和责任感", "心理素质", "身体素质"];
    var max_ab_name = ["", "", "", "", ""];
    var max_ab_value = [0, 0, 0, 0, 0];
    ability.addEventListener('click', function () {
        axios.post("/getmajor_ability", {
            name: major_info_names[hot_major_idx] //传递要查询的专业能力 返回指定专业的数据
        }).then((result) => {
            //选出value值最大的五种能力
            let all_value = result.data[0].value;
            var max = 0;
            var maxidx = -1;
            for (var i = 0; i < 5; i++) { //找出五种
                for (var j = 0; j < all_value.length; j++) { //找到当前最大的value值
                    if (all_value[j] > max) {
                        max = all_value[j];
                        maxidx = j;
                    }
                }
                max_ab_name[i] = ab_name[maxidx]; //获取当前最大能力名字
                max_ab_value[i] = all_value[maxidx]; //获取当前最大能力值
                all_value[maxidx] = 0; //设置当前最大能力值为0 以便找到下一个最大能力值
                max = 0;//设置保存的最大能力值为0
            }
            //重绘必备能力的echarts图表
            console.log(max_ab_name);
            // 修改 indicator 数组
            option10.radar[0].indicator = [  //设置为70使得比例看着更加饱满
                { text: max_ab_name[0], max: 70 },
                { text: max_ab_name[1], max: 70 },
                { text: max_ab_name[2], max: 70 },
                { text: max_ab_name[3], max: 70 },
                { text: max_ab_name[4], max: 70 }
            ];
            // 修改 value 数组
            option10.series[0].data[0].value = max_ab_value;
            // 应用新的配置
            myChart10.setOption(option10);
        });
    })
    option10 && myChart10.setOption(option10);
    //设置必备能力的echarts图
    var need_power = document.getElementById('need_power');
    var myChart10 = echarts.init(need_power);
    var option10;
    option10 = {
        color: ['#2359cc'],
        tooltip: { // 添加tooltip配置
            trigger: 'item',
            formatter: function (params) {
                return params.name + ': ' + params.value + '%<br/>';
            }
        },
        legend: {},
        radar: [
            {
                indicator: [
                    { text: "", max: 70 },
                    { text: "", max: 70 },
                    { text: "", max: 70 },
                    { text: "", max: 70 },
                    { text: "", max: 70 }
                ],
                fontSize: 20,
                center: ['50%', '60%'],
                radius: '53%',
                startAngle: 90,
                splitNumber: 5,
                shape: 'circle',
                splitArea: {
                    areaStyle: {
                        color:['#f7faff','#edf3ff']
                    }
                },
                axisLine: {
                    lineStyle: {
                        color:'#cbd7e5'
                    }
                },
                splitLine: {
                    lineStyle: {
                        color:'#dce5ef'
                    }
                }
            }
        ],
        series: [
            {
                type: 'radar',
                emphasis: {
                    lineStyle: {
                        width: 4
                    }
                },
                data: [
                    {
                        value: [0, 0, 0, 0, 0],
                        areaStyle: {
                            color: 'rgba(255, 228, 52, 0.6)'
                        }
                    }
                ]
            }
        ]
    };

    //设置相关专业图表---相关就业
    var hot_job = document.getElementById('hot_job');
    var job_find = [[60, 77, 56, 23, 55], [70, 40, 32, 75, 65], [43, 23, 40, 75, 38], [88, 60, 60, 32, 22], [70, 80, 55, 23, 40], [15, 35, 5, 30, 70]];//求职率
    hot_job.addEventListener('click', function () {
        axios.post("/gethot_job_salary", {
            name: major_info_names[hot_major_idx] //传递要查询的专业的热门工作 返回指定专业的数据
        }).then((result) => {
            console.log(result.data);
            let job_names = result.data.map(item => item.job);
            let job_salarys = result.data.map(item => item.salary);
            console.log(job_names);
            console.log(job_salarys);
            // 修改 横坐标和value 数组
            option12.xAxis[0].data = job_names;
            option12.series[1].data = job_salarys;
            option12.series[0].data = job_find[hot_major_idx];
            myChart12.setOption(option12);
        })
    })
    //绘制相关专业图表
    //就业率
    var job_about = document.getElementById('job_about');
    var myChart11 = echarts.init(job_about);
    var option11;
    option11 = {
        title: {
            text: '近三年平均就业率',
            top: '350',
            left: '14%'
        },
        tooltip: {
            trigger: 'item'
        },
        grid: {
            // 添加grid配置项
            left: 0,
            right: 0,
            bottom: 0,
            containLabel: true, // 自动适应标签高度
            height: 'auto' // 根据内容自动调整高度，这里因为饼图高度固定，所以可以不设置或设置一个大致的高度值如300
        },
        series: [
            {
                name: 'Access From',
                type: 'pie',
                radius: ['40%', '70%'],
                center: ['25%', '100%'],
                startAngle: 180,
                label: {
                    show: true,
                    formatter(param) {
                        return param.name + ' (' + param.percent * 2 + '%)';
                    }
                },
                data: [
                    { value: 70, name: '就业率' },
                    {
                        value: 30,
                        name: '失业率',
                        itemStyle: {
                            color: '#ccc'
                        }
                    },
                    {
                        value: 100,
                        itemStyle: {
                            color: 'none',
                            decal: {
                                symbol: 'none'
                            }
                        },
                        label: {
                            show: false
                        }
                    }
                ]
            }
        ]
    };
    option11 && myChart11.setOption(option11);

    //设置相关专业图表---热门工作
    var job_salary = document.getElementById('job_salary');
    var myChart12 = echarts.init(job_salary);
    var option12;
    const colors = ['#5470C6', '#EE6666'];
    option12 = {
        color: colors,
        tooltip: {
            trigger: 'axis',
            axisPointer: {
                type: 'cross'
            }
        },
        grid: {
            right: '20%'
        },
        legend: {
            data: ['求职率', '平均工资']
        },
        xAxis: [
            {
                type: 'category',
                axisTick: {
                    alignWithLabel: true
                },
                data: [
                    '数据分析师',
                    '算法工程师',
                    '运维人员',
                    '后端开发',
                    '前端开发'
                ]
            }
        ],
        yAxis: [
            {
                type: 'value',
                name: '求职率（口径未核实）',
                position: 'right',
                alignTicks: true,
                axisLine: {
                    show: true,
                    lineStyle: {
                        color: colors[0]
                    }
                },
                axisLabel: {
                    formatter: '{value}%'
                },
                max: 100 // 设置求职率的最大值为100%
            },
            {
                type: 'value',
                name: '平均工资（单位/周期未核实）',
                position: 'left',
                alignTicks: true,
                axisLine: {
                    show: true,
                    lineStyle: {
                        color: colors[1]
                    }
                },
                axisLabel: {
                    formatter: '{value}'
                },
                min: 0,
                max: 40 // 设置平均工资的最大值为30k（这里需要乘以1000，因为yAxis的max属性接受的是数值，而不是k）
            }
        ],
        series: [
            {
                name: '求职率',
                type: 'bar',
                data: [55, 45, 47, 83, 66]
            },
            {
                name: '平均工资',
                type: 'line',
                yAxisIndex: 1,
                data: [20, 30, 18, 27, 10]
            }
        ]
    };
    option12 && myChart12.setOption(option12);
    //点击切换热门工作和就业率 
    var job_btns = document.getElementsByClassName('job_btn');
    var job_imgs = document.getElementsByClassName('job_img');
    var nowidx = 0;
    for (let i = 0; i < job_btns.length; i++) {
        job_btns[i].setAttribute('index', i);
        job_btns[i].addEventListener('click', function () {
            job_imgs[nowidx].style.display = 'none';
            job_btns[nowidx].classList.remove('about_fouce');//选项变色
            nowidx = this.getAttribute('index');
            job_btns[nowidx].classList.add('about_fouce');//选项变色
            job_imgs[nowidx].style.display = 'block';
        })
    }


    //--------------------------------专业趋势---END-----------------------------------//

    // 反馈中国地图数据---//
    var china = document.getElementById('china');
    //初始化echarts实例
    var mychart1 = echarts.init(china);
    axios.post("/china").then((result) => {
        let mydata1 = result.data.data; //数据要和配置放在then函数当中 因为数据只作用于此函数 
        //let类型也起到相同作用 let 声明的变量只在其所在的代码块{}内有效
        //当使用 let 声明的变量所在代码块执行完毕后，该变量不会被全局保留，而是会被释放（即变为不可访问
        var option1 = {
            animation: false,

            backgroundColor: 'transparent', // 确保图表背景也透明
            title: {
                text: '2024年各省高考人数', //主题
                subtext: '单位:万(人)',
                top: 10,
                left: 'center'
            },
            tooltip: {
                trigger: 'item',
                formatter: '{b} : {c}万人', // 悬浮显示的提示框内容格式器
            },

            //左侧小导航图标
            visualMap: {
                show: true,
                x: 'left',
                y: '25%',
                splitList: [ //对应的数据
                    { start: 100, end: 120 }, { start: 81, end: 100 },
                    { start: 61, end: 80 }, { start: 41, end: 60 },
                    { start: 21, end: 40 }, { start: 0, end: 20 },
                ], //数据对应的颜色
                color: ['#133b86','#2359cc','#4979d7','#7fa5ed','#b3cbf5','#eaf1ff']
            },

            //配置属性
            series: [{
                name: '数据',
                type: 'map',
                labelLayout: {hideOverlap:true},
                mapType: 'china',
                roam: false, //拖动缩放关闭
                label: {
                    normal: {
                        show: true  //省份名称
                    },
                    emphasis: {
                        show: false
                    }
                },
                data: mydata1  //数据
            }]
        };
        //使用制定的配置项和数据显示图表
        mychart1.setOption(option1);
    })
    // 反馈中国地图数据---End//

    //---反馈十年高考数据---//
    var tenyears = document.getElementById('tenyears');
    var mychart2 = echarts.init(tenyears);
    axios.post("/tenYearsTestNumb").then((result) => {
        let years = result.data.data.map(item => item.year);
        let numbs = result.data.data.map(item => item.numb);
        var option2 = {
            color:['#2359cc'], grid:{left:54,right:22,top:75,bottom:48},
            title: {
                text: Math.min(...years)+'–'+Math.max(...years)+' 年高考报名人数',
                subtext: '单位:万(人)'
            },
            xAxis: {
                type: 'category',
                data: years
            },
            yAxis: {
                type: 'value',
                interval: 100
            },
            tooltip: {
                trigger: 'item', // 触发方式为数据项图形触发，默认是鼠标hover时显示
                formatter: '{b} 年: {c}万人', // 提示框内容格式器 
            },
            series: [
                {
                    data: numbs,
                    type: 'bar',
                    itemStyle: {
                        emphasis: { // 高亮（鼠标悬浮）时的颜色
                            color: '#2ca02c'
                        }
                    }
                }
            ]

        };
        mychart2.setOption(option2);
        const homeTrend = document.getElementById('home-trend-chart');
        if (homeTrend) {
            echarts.init(homeTrend).setOption({
                color:['#2359cc'], grid:{left:52,right:20,top:20,bottom:36},
                xAxis:{type:'category',data:years}, yAxis:{type:'value'},
                tooltip:option2.tooltip,
                series:[{type:'bar',data:numbs,barMaxWidth:34,itemStyle:{borderRadius:[4,4,0,0]}}]
            });
        }
    })
    //---反馈近10年高考数据End---//




    //---反馈近3+3各省高考本科线---//
    var score33 = document.getElementById('score33');
    var mychart3 = echarts.init(score33)
    axios.post("/newtestscore33").then((result) => {
        let years = result.data.data.year.slice() //year集合 而不是每行元素的year
        let provinces = result.data.data.province
        let score0 = result.data.data.score0;
        let score1 = result.data.data.score1;
        let score2 = result.data.data.score2;
        let score3 = result.data.data.score3;
        let score4 = result.data.data.score4;
        var option3;
        var app = {};
        const posList = [
            'left',
            'right',
            'top',
            'bottom',
            'inside',
            'insideTop',
            'insideLeft',
            'insideRight',
            'insideBottom',
            'insideTopLeft',
            'insideTopRight',
            'insideBottomLeft',
            'insideBottomRight'
        ];
        app.configParameters = {
            rotate: {
                min: -90,
                max: 90
            },
            align: {
                option3s: {
                    left: 'left',
                    center: 'center',
                    right: 'right'
                }
            },
            verticalAlign: {
                option3s: {
                    top: 'top',
                    middle: 'middle',
                    bottom: 'bottom'
                }
            },
            position: {
                option3s: posList.reduce(function (map, pos) {
                    map[pos] = pos;
                    return map;
                }, {})
            },
            distance: {
                min: 0,
                max: 100
            }
        };
        app.config = {
            rotate: 90,
            align: 'left',
            verticalAlign: 'middle',
            position: 'insideBottom',
            distance: 15,
            onChange: function () {
                const labelOption = {
                    rotate: app.config.rotate,
                    align: app.config.align,
                    verticalAlign: app.config.verticalAlign,
                    position: app.config.position,
                    distance: app.config.distance
                };
                mychart3.setOption({
                    series: [
                        {
                            label: {show:false}
                        },
                        {
                            label: {show:false}
                        },
                        {
                            label: {show:false}
                        },
                        {
                            label: {show:false}
                        }
                    ]
                });
            }
        };
        const labelOption = {
            show: true,
            position: app.config.position,
            distance: app.config.distance,
            align: app.config.align,
            verticalAlign: app.config.verticalAlign,
            rotate: app.config.rotate,
            formatter: '{c}  {name|{a}}',
            fontSize: 16,
            rich: {
                name: {}
            }
        };
        option3 = {
            tooltip: {
                trigger: 'axis',
                axisPointer: {
                    type: 'shadow'
                }
            },
            legend: {
                top: 25,
                data: provinces
            },

            xAxis: [
                {
                    type: 'category',
                    axisTick: { show: false },
                    data: years
                }
            ],
            toolbox: {
                show: true,
                orient: 'vertical',
                left: 'right',
                top: 'center'
            },
            yAxis: [
                {
                    type: 'value'
                }
            ],
            series: [
                {
                    name: provinces[0],
                    type: 'bar',
                    barGap: 0,
                    label: {show:false},
                    emphasis: {
                        focus: 'series'
                    },
                    data: score0
                },
                {
                    name: provinces[1],
                    type: 'bar',
                    label: {show:false},
                    emphasis: {
                        focus: 'series'
                    },
                    data: score1
                },
                {
                    name: provinces[2],
                    type: 'bar',
                    color: 'rgb(238, 102, 102)',
                    label: {show:false},
                    emphasis: {
                        focus: 'series'
                    },
                    data: score2
                },
                {
                    name: provinces[3],
                    type: 'bar',
                    color: 'rgb(250, 200, 88)',
                    label: {show:false},
                    emphasis: {
                        focus: 'series'
                    },
                    data: score3
                },
                {
                    name: provinces[4],
                    type: 'bar',
                    color: 'rgb(120, 100, 78)',
                    label: {show:false},
                    emphasis: {
                        focus: 'series'
                    },
                    data: score4
                }
            ]
        };
        option3.title = {
            text: '新高考3+3各省本科录取分数线统计', // 标题文本内容
            left: 'center', // 标题位置，这里设置为居中显示
            top: 0, // 标题距离顶部的距离
            textStyle: { // 标题文本样式
                fontSize: 18,
                fontWeight: 'bold',
            }
        };
        option3 && mychart3.setOption(option3);
    })
    //---反馈近3+3各省高考本科线---End//

    //新高考选科占比//
    var major_rate = document.getElementById('major_rate');
    var mychart4 = echarts.init(major_rate);
    axios.post("/majorrate").then((result) => {
        var option4 = {
            title: {
                text: '新高考各选科占比',
                subtext: '单位%(百分比)',
                left: 'center'
            },
            tooltip: {
                trigger: 'item'
            },
            legend: {
                orient: 'vertical',
                left: 'left',
                color: 'rgb(165, 162, 162)'
            },
            toolbox: {
                show: true,
                orient: 'vertical',
                left: 'right',
                top: 'center'
            },
            series: [
                {
                    name: '占比%',
                    type: 'pie',
                    radius: '50%',
                    center: ['57%', '45%'],
                    data: result.data.data,
                    emphasis: {
                        itemStyle: {
                            shadowBlur: 10,
                            shadowOffsetX: 0,
                            shadowColor: 'rgba(0, 0, 0, 0.5)'
                        }
                    }
                }
            ]
        };
        option4 && mychart4.setOption(option4);
    })
    //新高考选科占比---End//

    //"新高考各科目可选专业占比//
    var major_select_rate = document.getElementById('major_select_rate');
    var mychart5 = echarts.init(major_select_rate);
    axios.post("/majorselectrate").then((result) => {
        let names = result.data.data.map(item => item.name);
        let values = result.data.data.map(item => item.value),
            option5 = {
                title: {
                    text: '新高考各科目可选专业占比',
                    subtext: '单位:%(百分比)'
                },
                xAxis: {
                    type: 'category',
                    data: names,
                    axisLabel: { // 调整X轴标签配置
                        interval: 0, // 设置为0强制显示所有标签
                    }
                },
                yAxis: {
                    type: 'value',
                    interval: 10
                },
                tooltip: {
                    trigger: 'item', // 触发方式为数据项图形触发，默认是鼠标hover时显示
                    formatter: '{b} : {c}%', // 提示框内容格式器 
                },
                series: [
                    {
                        data: values,
                        type: 'bar',
                        itemStyle: {
                            emphasis: { // 高亮（鼠标悬浮）时的颜色
                                color: '#2ca02c'
                            },
                            normal: { // 对于非高亮状态的颜色设置
                                color: function (params) {
                                    if (params.value > 90) {
                                        return 'rgb(238, 102, 102)';
                                    } else {
                                        return 'rgb(84, 112, 198)'; // 默认颜色为绿色
                                    }
                                }
                            },
                        }
                    }
                ]
            };
        option5 && mychart5.setOption(option5);
    })


    //---旧高考各省理科分数线---//

    var old_score_science = document.getElementById('old_score_science');
    var mychart6 = echarts.init(old_score_science, null, {
        renderer: 'canvas',  //配置数据图图基本属性
        useDirtyRect: false
    });

    var option6;
    $.getJSON(  //开启服务器从本地读取 不读取服务器传来的 弊端是只能本地访问
        "/oldtestscore",
        function (_rawData) {
            run(_rawData);
            run1(_rawData);
        }
    );
    function run(_rawData) {
        const subjects = [  //存放科目 用于匹配数据
            '贵州(理科一批)',
            '贵州(理科二批)',
            '山西(理科一批)',
            '山西(理科二批)',
            '内蒙古(理科一批)',
            '内蒙古(理科二批)',
            '吉林(理科一批)',
            '吉林(理科二批)',
            '黑龙江(理科一批)',
            '黑龙江(理科二批)',
            '安徽(理科一批)',
            '安徽(理科二批)',
            '江西(理科一批)',
            '江西(理科二批)',
            '河南(理科一批)',
            '河南(理科二批)',
            '广西(理科一批)',
            '广西(理科二批)',
            '四川(理科一批)',
            '四川(理科二批)',
            '云南(理科一批)',
            '云南(理科二批)',
            '陕西(理科一批)',
            '陕西(理科二批)',
            '甘肃(理科一批)',
            '甘肃(理科二批)',
            '青海(理科一批)',
            '青海(理科二批)',
            '宁夏(理科一批)',
            '宁夏(理科二批)',
            '新疆(理科一批)',
            '新疆(理科二批)'
        ];
        const datasetWithFilters = [];  //空数组用于存放过滤的数据
        const seriesList = []; //空数组 用于存放每条线的配置
        echarts.util.each(subjects, function (Province) { //遍历subjects数组
            var datasetId = 'dataset_' + Province; //自定义创建唯一的ID
            datasetWithFilters.push({  //向datasetWithFilters存入数据
                id: datasetId,
                fromDatasetId: 'dataset_raw',
                transform: {  //操作
                    type: 'filter', //进行过滤
                    config: { //过滤条件
                        and: [
                            { dimension: 'Province', '=': Province } //只加入数据中subject值相同的 例如2024年 物化生 和2025年 物化生
                        ]
                    }
                }
            });
            seriesList.push({ //加入每条线的配置
                type: 'line',
                datasetId: datasetId,
                showSymbol: false,
                name: Province,
                endLabel: {
                    show: true,
                    fontSize: 10,
                    left: 10,
                    formatter: function (params) {  //设置悬浮输出的数据 0为省份批次 1为分数 2为年份
                        return '   ' + params.value[0] + ': ' + params.value[1]; //额外空白字符调位置 这里left用不了
                    }
                },
                labelLayout: {
                    moveOverlap: 'shiftY'
                },
                emphasis: {
                    focus: 'series'
                },
                encode: {
                    x: 'Year',
                    y: 'Score',
                    label: ['省份', '分数'],
                    itemName: 'Year',
                    tooltip: ['Score']
                }
            });
        });
        option6 = {
            animationDuration: 10000,
            dataset: [
                {
                    id: 'dataset_raw',
                    source: _rawData
                },
                ...datasetWithFilters
            ],
            title: {
                text: '旧高考理科一批二批分数线'
            },
            tooltip: {
                order: 'valueDesc',
                trigger: 'axis'
            },
            xAxis: {
                type: 'category',
                nameLocation: 'middle'
            },
            yAxis: {
                name: '分数线',
                min: 240, // 设置y轴的最小值（起始值）
                max: 560,
                interval: 10, // 设置y轴的步长（刻度间隔）
            },
            grid: {
                right: 140
            },
            series: seriesList
        };
        mychart6.setOption(option6);
    }
    var old_score_liberal = document.getElementById('old_score_liberal');
    var mychart7 = echarts.init(old_score_liberal, null, {
        renderer: 'canvas',  //配置数据图图基本属性
        useDirtyRect: false
    });
    var option7
    function run1(_rawData) {
        const subjects = [
            "贵州(文科一批)",
            "贵州(文科二批)",
            "山西(文科一批)",
            "山西(文科二批)",
            "吉林(文科一批)",
            "吉林(文科二批)",
            "安徽(文科一批)",
            "安徽(文科二批)",
            "江西(文科一批)",
            "江西(文科二批)",
            "河南(文科一批)",
            "河南(文科二批)",
            "广西(文科一批)",
            "广西(文科二批)",
            "四川(文科一批)",
            "四川(文科二批)",
            "云南(文科一批)",
            "云南(文科二批)",
            "陕西(文科一批)",
            "陕西(文科二批)",
            "甘肃(文科一批)",
            "甘肃(文科二批)",
            "青海(文科一批)",
            "青海(文科二批)",
            "宁夏(文科一批)",
            "宁夏(文科二批)",
            "新疆(文科一批)",
            "新疆(文科二批)",
            "内蒙古(文科一批)",
            "内蒙古(文科二批)",
            "黑龙江(文科一批)",
            "黑龙江(文科二批)"
        ];
        const datasetWithFilters = [];  //空数组用于存放过滤的数据
        const seriesList = []; //空数组 用于存放每条线的配置
        echarts.util.each(subjects, function (Province) { //遍历subjects数组
            var datasetId = 'dataset_' + Province; //自定义创建唯一的ID
            datasetWithFilters.push({  //向datasetWithFilters存入数据
                id: datasetId,
                fromDatasetId: 'dataset_raw',
                transform: {  //操作
                    type: 'filter', //进行过滤
                    config: { //过滤条件
                        and: [
                            { dimension: 'Province', '=': Province } //只加入数据中subject值相同的 例如2024年 物化生 和2025年 物化生
                        ]
                    }
                }
            });
            seriesList.push({ //加入每条线的配置
                type: 'line',
                datasetId: datasetId,
                showSymbol: false,
                name: Province,
                endLabel: {
                    show: true,
                    fontSize: 10,
                    formatter: function (params) {  //设置悬浮输出的数据 0为省份批次 1为分数 2为年份
                        return '   ' + params.value[0] + ': ' + params.value[1]; //额外空白字符调位置 这里left用不了
                    }
                },
                labelLayout: {
                    moveOverlap: 'shiftY'
                },
                emphasis: {
                    focus: 'series'
                },
                encode: {
                    x: 'Year',
                    y: 'Score',
                    itemName: 'Year',
                    tooltip: ['Score']
                }
            });
        });
        option7 = {
            animationDuration: 10000,
            dataset: [
                {
                    id: 'dataset_raw',
                    source: _rawData
                },
                ...datasetWithFilters
            ],
            title: {
                text: '旧高考文科一批二批分数线'
            },
            tooltip: {
                order: 'valueDesc',
                trigger: 'axis'
            },
            xAxis: {
                type: 'category',
                nameLocation: 'middle',
            },
            yAxis: {
                name: '分数线',
                min: 300, // 设置y轴的最小值（起始值）
                max: 580,
                interval: 10, // 设置y轴的步长（刻度间隔）
            },
            grid: {
                right: 140
            },
            series: seriesList
        };
        mychart7.setOption(option7);
    }

    //---旧高考各省理科分数线---END//

    //---新高考3+2+1各省分数线---//
    var score321s = document.getElementById('score321s');
    var mychart9 = echarts.init(score321s);
    var option9;
    option9 = {
        legend: {
            orient: 'vertical', // 设置为垂直布局
            top: '20%', // 将 legend 的顶部对齐到容器中心
            left: 'right', // 将 legend 放置在容器右侧
            right: '10%', // 设置与容器右侧的距离
            itemGap: 20, // 设置每个图例项之间的间距}
        },
        tooltip: {},
        title: {
            text: '新高考3+2+1各省物理类本科批',
            subtext: '分数线',
        },
        dataset: {
            dimensions: [
                'product',
                '河北',
                '辽宁',
                '江苏',
                '福建',
                '湖北',
                '湖南',
                '广东',
                '重庆'
            ],
            source: [
                {
                    product: '2021',
                    河北: 412,
                    辽宁: 336,
                    江苏: 417,
                    湖北: 397,
                    湖南: 434,
                    广东: 432,
                    重庆: 446
                },
                {
                    product: '2022',
                    河北: 430,
                    辽宁: 362,
                    江苏: 429,
                    福建: 428,
                    湖北: 409,
                    湖南: 414,
                    广东: 445,
                    重庆: 411
                },
                {
                    product: '2023',
                    河北: 430,
                    辽宁: 404,
                    江苏: 474,
                    福建: 453,
                    湖北: 426,
                    湖南: 428,
                    广东: 433,
                    重庆: 407
                }
            ]
        },
        xAxis: { type: 'category' },
        yAxis: {},
        series: [
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' }
        ]
    };

    option9 && mychart9.setOption(option9);

    var score321h = document.getElementById('score321h');
    var mychart9 = echarts.init(score321h);
    var option9;

    option9 = {
        legend: {
            orient: 'vertical', // 设置为垂直布局
            top: '20%', // 将 legend 的顶部对齐到容器中心
            left: 'right', // 将 legend 放置在容器右侧
            right: '10%', // 设置与容器右侧的距离
            itemGap: 20, // 设置每个图例项之间的间距}
        },
        tooltip: {},
        title: {
            text: '新高考3+2+1各省历史类本科批',
            subtext: '分数线',
        },
        dataset: {
            dimensions: [
                'product',
                '河北',
                '辽宁',
                '江苏',
                '福建',
                '湖北',
                '湖南',
                '广东',
                '重庆'
            ],
            source: [
                {
                    product: '2021',
                    河北: 439,
                    辽宁: 360,
                    江苏: 448,
                    福建: 431,
                    湖北: 424,
                    湖南: 415,
                    广东: 439,
                    重庆: 406
                },
                {
                    product: '2022',
                    河北: 443,
                    辽宁: 404,
                    江苏: 471,
                    福建: 468,
                    湖北: 435,
                    湖南: 451,
                    广东: 437,
                    重庆: 415
                },
                {
                    product: '2023',
                    河北: 454,
                    辽宁: 456,
                    江苏: 476,
                    湖北: 463,
                    湖南: 466,
                    广东: 448,
                    重庆: 456
                }
            ]
        },
        xAxis: { type: 'category' },
        yAxis: {},
        series: [
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' },
            { type: 'bar' }
        ]
    };

    option9 && mychart9.setOption(option9);
    //---新高考3+2+1各省分数线---END//
    //---------------------------------首页JS---End--------------------------------------//



}