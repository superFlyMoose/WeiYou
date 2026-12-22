package com.weiyou.mall.entity.es;

import com.weiyou.mall.entity.Goods;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 商品 ES 文档，索引名 weiyou_goods。
 * 索引和 mapping 由 EsIndexInitializer 按配置创建，才能注入 IK 分词，所以这里 createIndex = false。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "weiyou_goods", createIndex = false)
public class GoodsDoc {

    /** 文档 id，同时当商品 id 回查 */
    @Id
    private Long goodsId;

    @Field(type = FieldType.Text)
    private String goodsName;

    @Field(type = FieldType.Text)
    private String goodsIntro;

    @Field(type = FieldType.Text)
    private String goodsDetailContent;

    @Field(type = FieldType.Keyword)
    private Long goodsCategoryId;

    @Field(type = FieldType.Keyword)
    private String categoryName;

    @Field(type = FieldType.Keyword)
    private String goodsCoverImg;

    @Field(type = FieldType.Double)
    private BigDecimal sellingPrice;

    @Field(type = FieldType.Double)
    private BigDecimal originalPrice;

    @Field(type = FieldType.Integer)
    private Integer stockNum;

    @Field(type = FieldType.Keyword)
    private String tag;

    @Field(type = FieldType.Integer)
    private Integer goodsSales;

    /** 上架状态：0 下架，1 上架 */
    @Field(type = FieldType.Integer)
    private Integer goodsStatus;

    @Field(type = FieldType.Date)
    private Date createTime;

    public static GoodsDoc from(Goods g, String categoryName) {
        GoodsDoc doc = new GoodsDoc();
        doc.setGoodsId(g.getGoodsId());
        doc.setGoodsName(g.getGoodsName());
        doc.setGoodsIntro(g.getGoodsIntro());
        doc.setGoodsDetailContent(g.getGoodsDetailContent());
        doc.setGoodsCategoryId(g.getGoodsCategoryId());
        doc.setCategoryName(categoryName);
        doc.setGoodsCoverImg(g.getGoodsCoverImg());
        doc.setSellingPrice(g.getSellingPrice());
        doc.setOriginalPrice(g.getOriginalPrice());
        doc.setStockNum(g.getStockNum());
        doc.setTag(g.getTag());
        doc.setGoodsSales(g.getGoodsSales());
        doc.setGoodsStatus(g.getGoodsStatus());
        doc.setCreateTime(g.getCreateTime());
        return doc;
    }
}
