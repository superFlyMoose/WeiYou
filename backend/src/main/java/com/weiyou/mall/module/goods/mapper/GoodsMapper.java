package com.weiyou.mall.module.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.Goods;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 商品 Mapper，负责商品查询、库存原子增减和运营看板统计。
 */
public interface GoodsMapper extends BaseMapper<Goods> {

    /**
     * 按分类分页查询在售商品。
     *
     * @param categoryId 分类 id
     * @param offset     起始偏移量
     * @param limit      返回条数
     * @return 商品列表
     */
    List<Goods> selectByCategoryId(@Param("categoryId") Long categoryId,
                                    @Param("offset") int offset,
                                    @Param("limit") int limit);

    /**
     * 统计分类下的在售商品数。
     *
     * @param categoryId 分类 id
     * @return 商品数量
     */
    int countByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 按关键词搜索商品，分类名命中时连同子分类商品一起返回，ES 不可用时走这里。
     *
     * @param keyword 搜索关键词
     * @return 匹配的商品列表
     */
    List<Goods> search(@Param("keyword") String keyword);

    /**
     * 查询全部在售商品，DB 兜底搜索在无关键词时使用。
     *
     * @return 在售商品列表
     */
    List<Goods> selectAllOnSale();

    /**
     * 查询销量前 N 的在售商品，首页推荐用。
     *
     * @param limit 返回条数
     * @return 商品列表
     */
    List<Goods> selectOnSale(@Param("limit") int limit);

    /**
     * 查询后台商品列表，包含下架商品。
     *
     * @return 商品列表
     */
    List<Goods> selectAllForAdmin();

    /**
     * 修改商品上下架状态。
     *
     * @param goodsId     商品 id
     * @param goodsStatus 上架状态：0 下架，1 上架
     * @return 影响行数
     */
    int updateStatus(@Param("goodsId") Long goodsId, @Param("goodsStatus") Integer goodsStatus);

    /**
     * 扣减库存，仅当库存充足时更新成功。
     *
     * @param goodsId 商品 id
     * @param count   扣减数量
     * @return 影响行数，大于 0 表示扣减成功
     */
    int decrementStock(@Param("goodsId") Long goodsId, @Param("count") Integer count);

    /**
     * 回补库存，关单或取消时释放下单预扣的库存。
     *
     * @param goodsId 商品 id
     * @param count   回补数量
     * @return 影响行数
     */
    int incrementStock(@Param("goodsId") Long goodsId, @Param("count") Integer count);

    /**
     * 累加商品销量，在 SQL 中累加以避免并发覆盖。
     *
     * @param goodsId 商品 id
     * @param count   累加数量
     * @return 影响行数
     */
    int incrementSales(@Param("goodsId") Long goodsId, @Param("count") Integer count);

    /**
     * 运营看板：各分类销量占比，按 goods_sales 汇总取前 6。
     *
     * @return 分类名称和销量的聚合结果
     */
    @Select("SELECT c.category_name AS categoryName, SUM(g.goods_sales) AS sales " +
            "FROM weiyou_goods g JOIN weiyou_goods_category c ON g.goods_category_id = c.category_id " +
            "WHERE g.is_deleted = 0 GROUP BY c.category_id ORDER BY sales DESC LIMIT 6")
    List<Map<String, Object>> selectCategoryShare();

    /**
     * 运营看板：库存最低的 N 个商品，不设阈值，保证图表有数据。
     *
     * @param n 返回条数
     * @return 商品 id、名称和库存的聚合结果
     */
    @Select("SELECT goods_id AS goodsId, goods_name AS goodsName, stock_num AS stockNum " +
            "FROM weiyou_goods WHERE is_deleted = 0 " +
            "ORDER BY stock_num ASC LIMIT #{n}")
    List<Map<String, Object>> selectLowStockTopN(@Param("n") int n);
}
