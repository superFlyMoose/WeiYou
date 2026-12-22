# Elasticsearch 8.15.3 + IK 中文分词插件（analysis-ik 版本须与 ES 严格一致）
# 国内环境走 INFINI Labs 镜像源下载；--batch 自动接受插件的 SocketPermission
FROM docker.elastic.co/elasticsearch/elasticsearch:8.15.3

RUN bin/elasticsearch-plugin install --batch \
    https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.15.3.zip
