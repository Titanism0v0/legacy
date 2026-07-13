package com.overseas.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** Metadata for sensitive files that must never be exposed from the static upload root. */
@Data
@TableName("upload_asset")
public class UploadAsset {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ownerUserId;
    private String assetType;
    private String relativePath;
    private String boundType;
    private Long boundId;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
}
