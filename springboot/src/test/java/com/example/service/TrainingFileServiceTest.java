package com.example.service;

import com.example.entity.TrainingFile;
import com.example.exception.CustomException;
import com.example.mapper.TrainingFileMapper;
import com.example.service.TrainingCategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * TrainingFileService 单元测试
 * 测试培训文件管理和统计功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("培训文件服务测试")
class TrainingFileServiceTest {

    @Mock
    private TrainingFileMapper trainingFileMapper;

    @Mock
    private TrainingCategoryService trainingCategoryService;

    @InjectMocks
    private TrainingFileService trainingFileService;

    private TrainingFile trainingFile;

    @BeforeEach
    void setUp() {
        trainingFile = new TrainingFile();
        trainingFile.setId(1);
        trainingFile.setTitle("Java编程基础教程");
        trainingFile.setFileName("java_basic.pdf");
        trainingFile.setFilePath("/files/java_basic.pdf");
        trainingFile.setFileType("PDF");
        trainingFile.setFileSize(2621440L);  // 2.5MB in bytes
        trainingFile.setCategory("技术培训");
        trainingFile.setUploaderId(1);
        trainingFile.setUploaderName("管理员");
        trainingFile.setDownloadCount(0);
    }

    // ==================== addFile 测试 ====================

    @Test
    @DisplayName("添加文件 - 成功")
    void addFile_Success() {
        // Arrange
        when(trainingCategoryService.existsByName("技术培训")).thenReturn(true);
        when(trainingFileMapper.selectByTitle("Java编程基础教程")).thenReturn(null);
        when(trainingFileMapper.insert(any(TrainingFile.class))).thenReturn(1);

        // Act
        trainingFileService.addFile(trainingFile);

        // Assert
        verify(trainingFileMapper).selectByTitle("Java编程基础教程");
        verify(trainingFileMapper).insert(any(TrainingFile.class));
    }

    @Test
    @DisplayName("添加文件 - 文件为空抛异常")
    void addFile_NullFile_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.addFile(null));

        assertEquals("文件信息不能为空", exception.getMessage());
        verify(trainingFileMapper, never()).insert(any(TrainingFile.class));
    }

    @Test
    @DisplayName("添加文件 - 标题为空抛异常")
    void addFile_NullTitle_ThrowsException() {
        // Arrange
        trainingFile.setTitle(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.addFile(trainingFile));

        assertEquals("文件标题不能为空", exception.getMessage());
        verify(trainingFileMapper, never()).insert(any(TrainingFile.class));
    }

    @Test
    @DisplayName("添加文件 - 文件名为空抛异常")
    void addFile_NullFileName_ThrowsException() {
        // Arrange
        trainingFile.setFileName(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.addFile(trainingFile));

        assertEquals("文件名称不能为空", exception.getMessage());
        verify(trainingFileMapper, never()).insert(any(TrainingFile.class));
    }

    @Test
    @DisplayName("添加文件 - 标题已存在抛异常")
    void addFile_TitleExists_ThrowsException() {
        // Arrange
        when(trainingCategoryService.existsByName("技术培训")).thenReturn(true);
        when(trainingFileMapper.selectByTitle("Java编程基础教程")).thenReturn(trainingFile);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.addFile(trainingFile));

        assertEquals("文件标题已存在", exception.getMessage());
        verify(trainingFileMapper, never()).insert(any(TrainingFile.class));
    }

    // ==================== deleteFile 测试 ====================

    @Test
    @DisplayName("删除文件 - 成功")
    void deleteFile_Success() {
        // Arrange
        when(trainingFileMapper.selectById(1)).thenReturn(trainingFile);
        when(trainingFileMapper.deleteById(1)).thenReturn(1);

        // Act
        trainingFileService.deleteFile(1);

        // Assert
        verify(trainingFileMapper).selectById(1);
        verify(trainingFileMapper).deleteById(1);
    }

    @Test
    @DisplayName("删除文件 - 文件不存在抛异常")
    void deleteFile_NotExists_ThrowsException() {
        // Arrange
        when(trainingFileMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.deleteFile(999));

        assertEquals("文件不存在", exception.getMessage());
        verify(trainingFileMapper, never()).deleteById(anyInt());
    }

    // ==================== updateFile 测试 ====================

    @Test
    @DisplayName("更新文件 - 成功")
    void updateFile_Success() {
        // Arrange
        TrainingFile updateFile = new TrainingFile();
        updateFile.setId(1);
        updateFile.setTitle("Java编程进阶教程");
        
        when(trainingFileMapper.selectById(1)).thenReturn(trainingFile);
        when(trainingFileMapper.selectByTitle("Java编程进阶教程")).thenReturn(null);
        when(trainingFileMapper.updateById(any(TrainingFile.class))).thenReturn(1);

        // Act
        trainingFileService.updateFile(updateFile);

        // Assert
        verify(trainingFileMapper).selectById(1);
        verify(trainingFileMapper).updateById(any(TrainingFile.class));
    }

    @Test
    @DisplayName("更新文件 - 标题重复抛异常")
    void updateFile_TitleDuplicate_ThrowsException() {
        // Arrange
        TrainingFile anotherFile = new TrainingFile();
        anotherFile.setId(2);
        anotherFile.setTitle("Spring框架教程");
        
        TrainingFile updateFile = new TrainingFile();
        updateFile.setId(1);
        updateFile.setTitle("Spring框架教程");
        
        when(trainingFileMapper.selectById(1)).thenReturn(trainingFile);
        when(trainingFileMapper.selectByTitle("Spring框架教程")).thenReturn(anotherFile);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.updateFile(updateFile));

        assertEquals("文件标题已存在", exception.getMessage());
        verify(trainingFileMapper, never()).updateById(any(TrainingFile.class));
    }

    // ==================== getFileById 测试 ====================

    @Test
    @DisplayName("根据ID查询文件 - 成功")
    void getFileById_Success() {
        // Arrange
        when(trainingFileMapper.selectById(1)).thenReturn(trainingFile);

        // Act
        TrainingFile result = trainingFileService.getFileById(1);

        // Assert
        assertNotNull(result);
        assertEquals("Java编程基础教程", result.getTitle());
        verify(trainingFileMapper).selectById(1);
    }

    @Test
    @DisplayName("根据ID查询文件 - 文件不存在抛异常")
    void getFileById_NotExists_ThrowsException() {
        // Arrange
        when(trainingFileMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.getFileById(999));

        assertEquals("文件不存在", exception.getMessage());
    }

    // ==================== getAllFiles 测试 ====================

    @Test
    @DisplayName("查询所有文件 - 成功")
    void getAllFiles_Success() {
        // Arrange
        List<TrainingFile> files = Arrays.asList(trainingFile);
        when(trainingFileMapper.selectAll()).thenReturn(files);

        // Act
        List<TrainingFile> result = trainingFileService.getAllFiles();

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(trainingFileMapper).selectAll();
    }

    // ==================== getFilesByCategory 测试 ====================

    @Test
    @DisplayName("按分类查询文件 - 成功")
    void getFilesByCategory_Success() {
        // Arrange
        List<TrainingFile> files = Arrays.asList(trainingFile);
        when(trainingFileMapper.selectByCategory("技术培训")).thenReturn(files);

        // Act
        List<TrainingFile> result = trainingFileService.getFilesByCategory("技术培训");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(trainingFileMapper).selectByCategory("技术培训");
    }

    // ==================== getPopularFiles 测试 ====================

    @Test
    @DisplayName("查询热门文件 - 成功")
    void getPopularFiles_Success() {
        // Arrange
        List<TrainingFile> files = Arrays.asList(trainingFile);
        when(trainingFileMapper.selectPopularFiles(10)).thenReturn(files);

        // Act
        List<TrainingFile> result = trainingFileService.getPopularFiles(10);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(trainingFileMapper).selectPopularFiles(10);
    }

    // ==================== incrementDownloadCount 测试 ====================

    @Test
    @DisplayName("增加下载次数 - 成功")
    void incrementDownloadCount_Success() {
        // Arrange
        when(trainingFileMapper.selectById(1)).thenReturn(trainingFile);
        when(trainingFileMapper.incrementDownloadCount(1)).thenReturn(1);

        // Act
        trainingFileService.incrementDownloadCount(1);

        // Assert
        verify(trainingFileMapper).selectById(1);
        verify(trainingFileMapper).incrementDownloadCount(1);
    }

    @Test
    @DisplayName("增加下载次数 - 文件不存在抛异常")
    void incrementDownloadCount_NotExists_ThrowsException() {
        // Arrange
        when(trainingFileMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> trainingFileService.incrementDownloadCount(999));

        assertEquals("文件不存在", exception.getMessage());
        verify(trainingFileMapper, never()).incrementDownloadCount(anyInt());
    }

    // ==================== countAllFiles 测试 ====================

    @Test
    @DisplayName("统计文件总数 - 成功")
    void countAllFiles_Success() {
        // Arrange
        when(trainingFileMapper.countAll()).thenReturn(50);

        // Act
        int result = trainingFileService.countAllFiles();

        // Assert
        assertEquals(50, result);
        verify(trainingFileMapper).countAll();
    }

    // ==================== countFilesByCategory 测试 ====================

    @Test
    @DisplayName("按分类统计文件数 - 成功")
    void countFilesByCategory_Success() {
        // Arrange
        when(trainingFileMapper.countByCategory("技术培训")).thenReturn(15);

        // Act
        int result = trainingFileService.countFilesByCategory("技术培训");

        // Assert
        assertEquals(15, result);
        verify(trainingFileMapper).countByCategory("技术培训");
    }
}
