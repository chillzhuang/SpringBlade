/*
 SpringBlade 数据库升级脚本：5.0.2 → 5.1.0

 适用范围：已按 5.0.x 初始化的存量库。全新安装从 blade.mysql.all.create.sql 建库即含新列，无需执行本脚本。
 变更说明：租户表域名列由 domain 更名为 domain_url，实体属性同步改为 domainUrl，已有数据随列保留。
           须在启动 5.1.0 前执行，否则租户相关查询会因找不到 domain_url 列而失败。
           本语句只需执行一次，重复执行会因 domain 列已不存在而报错，不影响数据。
*/

-- 租户表域名列：domain → domain_url
ALTER TABLE `blade_tenant`
    CHANGE `domain` `domain_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '域名地址';
