# coding=utf-8
import numpy as np #用于处理大型多维数组和矩阵的Python库
import jieba #Jieba是一个流行的中文分词库，它可以对汉字文本进行精确、快速的分词。
#在这个场景下，它用于对中文评论文本进行分词处理，将连续的汉字序列分割成单独的词语。
import re #提供了正则表达式相关的功能。这里可能用来进行文本清洗，例如去除非汉字和英文字符。
#它通过对文本进行分词后统计每个词语出现的次数，从而将文本数据转换成词频矩阵，这是许多机器学习算法需要的输入形式。
# 在这个例子中，它被用来划分电影评论数据集的训练集和测试集。
import joblib  #用于保存模型到磁盘,方便下次不用训练测试直接用
from pathlib import Path
BASE_DIR = Path(__file__).resolve().parent

# 加载停用词
#[i.strip() for i in words.readlines()] 读取文件的每一行内容，
#并对每一行调用 strip() 函数去除首尾空白字符（如空格、制表符等）。这样得到的结果是一个包含所有停用词的列表。
#将处理过的停用词列表扩展（extend）到 stop_words 中
# 电影评论数据集
file_path = str(BASE_DIR / 'majorcomment.csv')
# 用户自定义字典
userdict = str(BASE_DIR / 'userdict.txt')
# 停用词
stopword_path = str(BASE_DIR / 'stopwords.txt')
# 加载用户自定义字典
jieba.load_userdict(userdict)
def load_stopwords(file_path):
    stop_words = []
    with open(file_path,encoding='UTF-8') as words:
        stop_words.extend([i.strip() for i in words.readlines()])
    return stop_words
# 对评论进行分词
def review_to_text(review):
    stop_words = load_stopwords(stopword_path)
    # 移除英文字符
    review = re.sub("[^\u4e00-\u9fa5^a-z^A-Z]",'',review)
    # 使用jieba切分评论
    review = jieba.cut(review)
    # 移除停用词
    if stop_words:
        all_stop_words =set(stop_words)
        words = [w for w in review if w not in all_stop_words]
    # 返回分词结果
    return words
# 在未来需要加载模型时
loaded_bayes_clf = joblib.load('trained_bayes_classifier.pkl')

# 然后可以使用加载后的模型进行预测
strpre = '计算机薪资待遇好,未来前景好'
strpre1 = '天坑专业!'
# 输出指定评论的情感分析结果
print('分词后:',[''.join(review_to_text(strpre))])
print('分词后:',[''.join(review_to_text(strpre1))])
prelabel = loaded_bayes_clf.predict([''.join(review_to_text(strpre))])
prelabel1 = loaded_bayes_clf.predict([''.join(review_to_text(strpre1))])
print(strpre,':',prelabel)
print(strpre1,':',prelabel1)
print('='*30)