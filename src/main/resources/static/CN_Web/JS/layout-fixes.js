/* Resize the existing ECharts instances when their real container or panel changes. */
(function(){
  window.addEventListener('load',function(){
    var pending=false;
    function resize(){
      if(pending)return;pending=true;
      window.requestAnimationFrame(function(){pending=false;
        document.querySelectorAll('[_echarts_instance_]').forEach(function(element){
          if(element.clientWidth>0&&element.clientHeight>0){var chart=echarts.getInstanceByDom(element);if(chart)chart.resize();}
        });
      });
    }
    window.addEventListener('resize',resize);
    if(window.ResizeObserver){var observer=new ResizeObserver(resize);document.querySelectorAll('[_echarts_instance_]').forEach(function(element){observer.observe(element);});}
    if(window.MutationObserver){var visible=new MutationObserver(resize);document.querySelectorAll('#main>.index,.item_main,.job_img,#prediction_gray,#question_result').forEach(function(element){visible.observe(element,{attributes:true,attributeFilter:['style']});});}
    resize();
  });
})();
