<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="code" value="${pageContext.errorData.statusCode}"/>
<c:set var="title" value="${code == 404 ? 'Not found' : code == 403 ? 'Not allowed' : code == 503 ? 'Unavailable' : 'Error'}"/>
<%@ include file="../includes/header.jsp" %>
<div class="text-center py-5">
    <h1 class="display-6"><c:out value="${title}"/></h1>
    <c:choose>
        <c:when test="${code == 404}"><p class="lead">We could not find that page or report.</p></c:when>
        <c:when test="${code == 403}"><p class="lead">You do not have access to this page, or the form had expired. Go back and try again.</p></c:when>
        <c:when test="${code == 503}"><p class="lead">The database is not reachable right now. Please try again in a moment.</p></c:when>
        <c:otherwise><p class="lead">Something went wrong on our side.</p></c:otherwise>
    </c:choose>
    <c:choose>
        <c:when test="${role == 'ADMIN'}"><a class="btn btn-primary" href="${ctx}/admin/accounts">Back to the accounts</a></c:when>
        <c:otherwise><a class="btn btn-primary" href="${ctx}/app/board">Back to the board</a></c:otherwise>
    </c:choose>
</div>
<%@ include file="../includes/footer.jsp" %>
